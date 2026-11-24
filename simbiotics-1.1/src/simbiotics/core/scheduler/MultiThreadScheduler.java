/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.core.scheduler;

import simbiotics.plugs.interfaces.iGUIFrame;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iScheduler;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.library.physics.systems.diffusion.StaticField;
import simbiotics.core.engine.Constants;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.resolvers.PerformanceMonitor;
import cx3dp.gui.simulation.OutD;
import cx3dp.gui.simulation.ShowObjectCount;
import cx3dp.gui.spacialOrganisation.WhatTheHellAreYouWaitingFor;
import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.parallelization.ObjectHandler.commands.AbstractComplexCommand;
import cx3dp.parallelization.ObjectHandler.commands.CommandManager;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.simulation.SimulationState;
import cx3dp.simulation.commands.GlobalObjectCounter;
import cx3dp.simulation.commands.RequestStage;
import cx3dp.simulation.commands.SpreadStage;
import cx3dp.spacialOrganisation.*;
import cx3dp.spacialOrganisation.commands.CommandCollector;
import cx3dp.spacialOrganisation.commands.RemoteMarginBox;
import cx3dp.utilities.*;
import cx3dp.utilities.export.IExporter;
import simbiotics.core.solvers.SolverManager;

import java.util.ArrayList;

/**
 * This class contains static methods to step through all the "runnable" CX3D objects
 * stored in a list in World to call their run() method. As far as physics is concerned,
 * the call to the run() method is only made if the object has some of it's state variables
 * being modified, or is in a situation where it might occur.
 *
 * @author rjd & fredericzubler
 *         <p/>
 *         x
 */
public class MultiThreadScheduler implements iScheduler {

    public static double diff_waiting_time = 200;
    public static boolean active = true;

    public static GUIFrame gui;

    public static ArrayList<iGUIFrame> frames;

    public static ArrayAccessHashTable nodes;
    public static ArrayList<iAgent> cells;

    public static String savename = "currentsave";
    public static double time_step = Constants.get("TIME_STEP");



    //////////////////////////////////////////////////////////////
    //////////        Constructors and copy             //////////
    //////////////////////////////////////////////////////////////

    public MultiThreadScheduler(){}
    public MultiThreadScheduler getCopy(){
        return new MultiThreadScheduler();
    }



    //////////////////////////////////////////////////////////////
    //////////               State                      //////////
    //////////////////////////////////////////////////////////////

    public static ArrayAccessHashTable getNodesToProcess(){
        return World.getInstance().getPhysicalNodes();
    }
    public static ArrayList<iAgent> getCellsToProcess(){
        return World.getInstance().getCellList();
    }



    //////////////////////////////////////////////////////////////
    //////////              Simulation                  //////////
    //////////////////////////////////////////////////////////////

    public static void simulateAStep(){
        PerformanceMonitor.startTimer("iteration");

        nodes = getNodesToProcess();
        execute_prefetchBasic();

        PerformanceMonitor.startTimer("biology");
        execute_biologymodulesBasic();
        PerformanceMonitor.stopTimer("biology");

        PerformanceMonitor.startTimer("biology_apply");
        execute_apply_biologymodulesBasic();
        PerformanceMonitor.stopTimer("biology_apply");

        PerformanceMonitor.startTimer("diffusion");
        execute_externalDiffusionReactionBasic();
        PerformanceMonitor.stopTimer("diffusion");

        PerformanceMonitor.startTimer("physics_run");
        execute_PhysicsBasic();
        PerformanceMonitor.stopTimer("physics_run");

        PerformanceMonitor.startTimer("physics_apply");
        execute_ApplyChangesBasic();
        PerformanceMonitor.stopTimer("physics_apply");

        PerformanceMonitor.startTimer("balance");
        if(SimulationState.getLocal().stage_counter % SimulationState.getLocal().balanceRound == 0)
            ajustGridResolutions();
        PerformanceMonitor.stopTimer("balance");

        SimulationState.getLocal().cycle_counter++;

        PerformanceMonitor.startTimer("draw");
        if(gui != null)
            gui.repaint();
        PerformanceMonitor.stopTimer("draw");

        World.getInstance().increaseWorldTime(Constants.get("TIME_STEP"));
        SpaceNodeFacade.setNewMaxRadius();

        PerformanceMonitor.stopTimer("iteration");

        if(!SimbioticsConfig.profiling)
            return;
        PerformanceMonitor.printTimers(n++);
    }


    public void simulateOneStep(){

        if(!SimbioticsConfig.parallel){
            simulateAStep();
            return;
        }

        PerformanceMonitor.startTimer("iteration");

        //System.out.println("MultiThreadScheduler.simulateOneStep(): start");
        SimulationState.getLocal();
        Timer.startRound();

        //Thread.yield();
        execute_output();

        TimeToken noexp = Timer.start("tot_time_noexp");
        TimeToken getnodes = Timer.start("getnodes");

        //GET NODES TO PROCESS
        nodes = getNodesToProcess();
        cells = getCellsToProcess();

        //DIFFUSION - PREPARATION
        for(PartitionManager partitionManager : PartitionManagerResolver.I().getLocalPartitions()){
            if(partitionManager.searchpartitions == null)
                partitionManager.gatherImportantLocalNeighbours();

        }
        execute_ObjectCounting();
        Timer.stop(getnodes);

        /** IF RUNNING ON SERVER ----------- check this out... **/
        if(Hosts.getNextActive() || Hosts.getPrevActive()){
            TimeToken fetchmargin = Timer.start("genmarg");
            //DiffusionNodeManager.getInstance().clearRemoteDiffusionNodes();
            //DiffusionNodeManager.getInstance().generateDiffusionMargin();

            //DIFFUSION - GENERATE MARGINS
            execute_GenMargins();
            ThreadHandler.waitForStopping();
            TimeToken diggmarg = Timer.start("genmarg_diff");
            DiffusionNodeManager.getInstance().generateDiffusionMargin();
            execute_genMarginBox();
            Timer.stop(diggmarg);

            ThreadHandler.waitForStopping();
            Timer.stop(fetchmargin);
            TimeToken commandsetup = Timer.start("commandsetup");
            for(String host : CommandCollector.commands.keySet()){

                WhatTheHellAreYouWaitingFor.waitfor(host + " sending", "sending to " + host + " : " + CommandCollector.get(host).margin.stage);

                CommandCollector.get(host).add(new SpreadStage(SimulationState.getLocal().getCopy()));
            }

            //		PartitionManagerResolver.getInstance().generateActiveHosts();
            CommandCollector.execute();

            //		Timer.start("send diffusion margins");

            //		Timer.stop("send diffusion margins");

            Timer.stop(commandsetup);
        }

        TimeToken othermachines = Timer.start("othermachines1");

        execute_checkforArival();
        ThreadHandler.waitForStopping();

        Timer.stop(othermachines);


        //PREFETCH
        TimeToken prefetch = Timer.start("prefetch");

        execute_prefetch();
        ThreadHandler.waitForStopping();
        Timer.stop(prefetch);


        //	DiffusionNodeManager.getInstance().debug_checkForRemoteNeighbourConsistensy();

        //nodes = getNodesToBioProcess();
        TimeToken bio = Timer.start("bio");
        /** EXECUTE BIO-MODULES (cell and local) **/
        // RUN BIOLOGY
        PerformanceMonitor.startTimer("biology");
        execute_biologymodules();

        PerformanceMonitor.stopTimer("biology");
        ThreadHandler.waitForStopping();
        Timer.stop(bio);

        // APPLY BIOLOGY
        PerformanceMonitor.startTimer("biology");

        apply_biologymodules();
        PerformanceMonitor.stopTimer("biology");
        ThreadHandler.waitForStopping();

        //System.out.println("MultiThreadScheduler.simulateOneStep(): physics calculate");

        /** EXECUTE PHYSICS **/
        TimeToken physics = Timer.start("physics");
        PerformanceMonitor.startTimer("physics_run");

        //DIFFUSION_EXTERNAL
        TimeToken diffusion = Timer.start("diffusion");
        PerformanceMonitor.startTimer("diffusion");
        execute_externalDiffusionReaction();
        PerformanceMonitor.stopTimer("diffusion");
        Timer.stop(diffusion);

        //RUN PHYSICS
        TimeToken execute_physics = Timer.start("execute_physics");
        execute_Physics();
        Timer.stop(execute_physics);

        PerformanceMonitor.startTimer("iteration");

        TimeToken physics_wait = Timer.start("physics_wait");
        ThreadHandler.waitForStopping();
        Timer.stop(physics_wait);

        PerformanceMonitor.stopTimer("physics_run");
        Timer.stop(physics);

        //APPLY PHYSICS
        TimeToken apply_changes = Timer.start("apply");
        PerformanceMonitor.startTimer("physics_apply");
        execute_ApplyPhysicsCalculations();

        ThreadHandler.waitForStopping();
        PerformanceMonitor.stopTimer("physics_apply");
        Timer.stop(apply_changes);


        PerformanceMonitor.startTimer("remote_changes");
        if(Hosts.getNextActive() || Hosts.getPrevActive()){
            TimeToken apply_remote_changes = Timer.start("apply remote changes");
            applyRemoteChanges();
            ThreadHandler.waitForStopping();
            CommandCollector.execute();
            Timer.stop(apply_remote_changes);
        }
        PerformanceMonitor.stopTimer("remote_changes");

        othermachines = Timer.start("othermachines2");
        InsertionHandler.StartArivalCheckers();
        ThreadHandler.waitForStopping();
        Timer.stop(othermachines);


        //TimeToken cashclearing = Timer.start("cashclearing");
        //PartitionManagerResolver.getInstance().clearCashes();
        SimulationState.getLocal().cycle_counter++;
        //ThreadHandler.waitForStopping();
        //Timer.stop(cashclearing);

        //		ShowConsoleOutput.println("start other machine");


        TimeToken balancing = Timer.start("balancingTime");
        spread_stage();

        PerformanceMonitor.startTimer("balance");
        if(SimulationState.getLocal().stage_counter % SimulationState.getLocal().balanceRound == 0){

            // RUN GARBAGE COLLECTOR
            System.gc();

            //System.out.println("MultiThreadScheduler.simulateOneStep(): doing balance round");
            OutD.println("stage counter is at:" + SimulationState.getLocal().stage_counter);
            OutD.println("getInstance'm in");
            //	othermachines = Timer.start("othermachines");
            //HANDSHAKE - Multimachine protocol
            MultiMachineHandshake();
            //	Timer.stop(othermachines);

            //System.out.println("MultiThreadScheduler.simulateOneStep(): checking grid resolution");
            /**ADJUST GRID RESOLUTION**/
            ajustGridResolutions();  /******************************* this function is where we partition if necessary **/

            spread_stage();
            //			AddressChangeTracker.updateRemoteHostsWithPartitions();
            MultiMachineHandshake();

            boolean changed = ManagedObjectBalancer.startBalanceProtocol();
            if(!active)
                Hosts.RegisterAtNextHost();

            while(!active){
                Thread.yield();
            } // wait for activation remoteley
            spread_stage();

            //			othermachines = Timer.start("othermachines");
            //HANDSHAKE - Multimachine protocol
            MultiMachineHandshake();
            //			Timer.stop(othermachines);


            for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions())
                p.gatherImportantLocalNeighbours();

            World.getInstance().clean();
            nodes = World.getInstance().getPhysicalNodes();
            PartitionManagerResolver.I().findCenter();
            updateNodesDependencies();
            //System.out.println("MultiThreadScheduler.simulateOneStep(): check diffusion heirarchy");
            for(PartitionManager partitionManager : PartitionManagerResolver.I().getLocalPartitions())
                partitionManager.checkDiffusionHirarchie();

        }


        PerformanceMonitor.stopTimer("balance");
        //System.out.println("MultiThreadScheduler.simulateOneStep(): finished balancing");

        Timer.stop(balancing);
        TimeToken lastpart = Timer.start("latpart");


        World.getInstance().increaseWorldTime(Constants.get("TIME_STEP"));
        SpaceNodeFacade.setNewMaxRadius();
        Timer.stop(noexp);

        execute_loggers();
        Timer.stop(lastpart);
        Timer.stopRound();
        SetProcessingTime();


        /** DRAW THE FRAME **/
        if(SimbioticsConfig.gui){
            PerformanceMonitor.startTimer("draw");

            for(iGUIFrame frame : frames)
                frame.repaint();
            PerformanceMonitor.stopTimer("draw");
        }
        PerformanceMonitor.stopTimer("iteration");
        //System.out.println("MultiThreadScheduler.simulateOneStep(): end");

        if(!SimbioticsConfig.profiling) return;
        PerformanceMonitor.printTimers(n++);
    }

    private static void SetProcessing() {

        double time =0;
        //time+=Timer.getLastTotal();
        //time-=Timer.getTimerTime("othermachines");
        time+=Timer.getTimerTime("prefetch");
        time+=Timer.getTimerTime("physics");
        time+=Timer.getTimerTime("bio");
        time+=Timer.getTimerTime("apply");
        time+=Timer.getTimerTime("latpart");

        SimulationState.getLocal().setProcessingTime(time);

    }

    private static void execute_externalDiffusion() {

            DiffusionNodeManager.getInstance().checkNeighbours();
            DiffusionNodeManager.getInstance().setToBeDiffused(World.getInstance().getChemicalMap().keySet());
            final ArrayList<AbstractDiffusionNode> temp =DiffusionNodeManager.getInstance().getLocalDiffusionNodes();
            final int size = temp.size()/binsize()+1;
            for (int k = 0;k<binsize();k++) {
                final int f = k;
                CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>(){
                    @Override
                    public boolean apply() {
                        //						TimeToken so = Timer.start("phys1*");
                        for(int m=f*size;m<(f+1)*size;m++)
                        {
                            if(m>=temp.size()) return false;
                            AbstractDiffusionNode p= (AbstractDiffusionNode) temp.get(m);
                            if(p==null) continue;
                            for(int i=0;i<getRuns();i++)
                            {
                                p.solve();
                            }

                        }
                        //						Timer.stop(so);
                        return false;
                    }
                });
            }

    }

    static int n = 0;

    private static void execute_loggers(){
        for(IExporter e : SimulationState.getLocal().exporters){
            e.process();
        }
    }


    private static void execute_ObjectCounting(){
        if(Hosts.getNextHost() == null){
            GlobalObjectCounter c = new GlobalObjectCounter();
            c.apply();
        }
    }

    private static void SetProcessingTime(){
        SimulationState.getLocal().setProcessingTime(Timer.getAllTimersTime());
    }


    private static void updateNodesDependencies(){
        World.getInstance().nodeListLock();
        nodes = World.getInstance().getPhysicalNodes();
        for(int i = 0; i < nodes.size(); i++){
            PhysicalNode n = nodes.getIfToBeProcessed(i);
            if(n == null) continue;
            n.updateDependenciesIgnoreTimestep();
        }
        World.getInstance().nodeListUnlock();
    }



    private static void applyRemoteChanges(){
        for(SingleRemotePartitionManager i : PartitionManagerResolver.I().getRemotePartitions()){
            i.applyCalculations();
        }
    }


    public static void execute_checkforArival(){
        for(final SingleRemotePartitionManager i : PartitionManagerResolver.I().getRemotePartitions()){
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    boolean t = i.prefetch();
                    return !t;
                }
            });

        }
    }

    public static void spread_stage(){
        SimulationState.getLocal().stage_counter++;
        SimulationState.getLocal().totalObjectCount = PartitionManagerResolver.I().getTotalLocalObjectsCount();
        (new SpreadStage(SimulationState.getLocal().getCopy())).remoteExecuteOnAllNeighbouringHosts();

    }

    public static HashT<String, HashT<Long, PhysicalNode>> sendToRemote = new HashT<String, HashT<Long, PhysicalNode>>();

    public static void execute_GenMargins(){
        sendToRemote = new HashT<String, HashT<Long, PhysicalNode>>();
        VecT<String> temp = Hosts.getHosts();

        for(String s : temp)
            sendToRemote.put(s, new HashT<Long, PhysicalNode>());

        final String localhost = Hosts.getLocalHost();
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    //					TimeToken so = Timer.start("genmarg1*");
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size()) return false;
                        Geometry n = (Geometry) nodes.get(m);
                        if(n == null) continue;
                        n.checkNeighbors(sendToRemote, localhost);
                    }
                    //					Timer.stop(so);
                    return false;
                }
            });
        }
    }


    public static void execute_GenMargins_NonParalell(){
        sendToRemote = new HashT<String, HashT<Long, PhysicalNode>>();
        for(String s : Hosts.getHosts()) sendToRemote.put(s, new HashT<Long, PhysicalNode>());

        String localhost = Hosts.getLocalHost();
        nodes = getNodesToProcess();
        for(int k = 0; k < nodes.size(); k++){
            Geometry n = (Geometry) nodes.get(k);
            if(n == null) continue;
            n.checkNeighbors(sendToRemote, localhost);
        }
    }

    public static void execute_genMarginBox(){
        for(String s : Hosts.getHosts()){
            if(!Hosts.isActive(s))
                continue;
            if(!sendToRemote.containsKey(s)){
                OutD.println("did not find any remote on " + s);
                sendToRemote.put(s, new HashT<Long, PhysicalNode>());
            }
            PartitionManagerResolver.I().getHostManager(s);
            CommandCollector c = CommandCollector.get(s);
            c.margin = new RemoteMarginBox<Boolean>(sendToRemote.get(s), SimulationState.getLocal().stage_counter, Hosts.getLocalHost());
            c.margin.prepareSend();
            c.diffMargin = DiffusionNodeManager.getInstance().getDiffusionMargin(s);
            c.diffMargin.prepareSend();
        }


    }

    public static void execute_prefetch(){
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size()) return false;
                        Geometry node = (Geometry) nodes.getIfToBeProcessed(m);
                        if(node == null) continue;
                        node.getSoNode().resolveTest();
                        node.prefetchDependencies();
                    }
                    return false;
                }
            });
        }
    }

    public static void execute_prefetchBasic(){
        for(int m = 0; m < getNodesToProcess().size(); m++){
            Geometry node = (Geometry) nodes.getIfToBeProcessed(m);
            if(node == null) continue;
            node.getSoNode().resolveTest();
            node.prefetchDependencies();
        }
    }

    public static int binsize(){
        return 4;
    }


    private static void ajustGridResolutions(){
        int lm = 0;

        if(World.getInstance().getDiffusionSolver() instanceof StaticField)
            return;



        while(PartitionManagerResolver.I().checkNSplit(SimbioticsConfig.max_nodes_per_pm)){
            lm++;
            System.out.println("MultiThreadScheduler.adjustGridResolutions() : split grid resolution (total splits = " + lm + ")");
            OutD.println("splited " + lm + " times");
        }

        for(PartitionManager partitionManager : PartitionManagerResolver.I().getLocalPartitions()){
            partitionManager.checkDiffusionHirarchie();
            if(partitionManager.searchpartitions == null)
                partitionManager.gatherImportantLocalNeighbours();
        }
    }


    private static void MultiMachineHandshake(){
        long milies = System.currentTimeMillis();
        while(!allServersReachedCurrentStage(milies)){
            try{
                Thread.sleep(0);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
        }
    }


    private static void execute_output(){
        OutD.println("Neighbour connection Data: " + SpaceNodeFacade.checked * 1.0 / SimulationState.getLocal().totalObjectCount + " "
                + SpaceNodeFacade.checkedIntense * 1.0 / SimulationState.getLocal().totalObjectCount + " "
                + SpaceNodeFacade.taken * 1.0 / SimulationState.getLocal().totalObjectCount + " " + SpaceNodeFacade.neighbours * 1.0 / SimulationState.getLocal().totalObjectCount);

        ShowObjectCount.checked = SpaceNodeFacade.checked;
        ShowObjectCount.checkedIntense = SpaceNodeFacade.checkedIntense;
        ShowObjectCount.taken = SpaceNodeFacade.taken;
        ShowObjectCount.nieghbours = SpaceNodeFacade.neighbours;

        SpaceNodeFacade.checked = 0;
        SpaceNodeFacade.checkedIntense = 0;
        SpaceNodeFacade.taken = 0;
        SpaceNodeFacade.neighbours = 0;
        OutD.println("step = " + SimulationState.getLocal().cycle_counter);

    }


    private static void execute_biologymodules(){
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    //					TimeToken so = Timer.start("bio1*");
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size()) return false;
                        Geometry n = (Geometry) nodes.getIfToBeProcessed(m);
                        if(n == null) continue;

                        if(n.getAgent() == null)
                            continue;
                        n.getAgent().run();

                    }
                    //					Timer.stop(so);
                    return false;
                }
            });
        }
    }

    private static void execute_biology(){
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size())
                            return false;

                        iAgent c = cells.get(m);
                        if(c == null)
                            continue;
                        c.run();

                    }
                    return false;
                }
            });
        }
    }

    private static void apply_biologymodules(){
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    //					TimeToken so = Timer.start("bio1*");
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size()) return false;
                        Geometry n = (Geometry) nodes.getIfToBeProcessed(m);
                        if(n == null) continue;
                        n.getAgent().apply();

                    }
                    //					Timer.stop(so);
                    return false;
                }
            });
        }
    }

    private static void execute_biologymodulesBasic(){
        for(int m = 0; m < getNodesToProcess().size(); m++){
            Geometry n = (Geometry) nodes.getIfToBeProcessed(m);
            if(n == null) continue;
            n.getAgent().run();
        }
    }

    private static void execute_apply_biologymodulesBasic(){
        for(int m = 0; m < getNodesToProcess().size(); m++){
            Geometry n = (Geometry) nodes.getIfToBeProcessed(m);
            if(n == null) continue;
            n.getAgent().apply();
        }
    }

    /*************** RUN THE PHYSICS **********************************/

    /**
     * Execute the physics for each Geometry
     **/
    private static void execute_Physics(){
        if(!SolverManager.isSolverActive("physics"))
            return;
        final int size = nodes.size() / binsize() + 1;

        // Loop through the binsize
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            // Pass a command to the CommandManager
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    for(int m = f * size; m < (f + 1) * size; m++){

                        if(m >= nodes.size()) return false;

                        // Get the geometry
                        Geometry geometry = (Geometry) nodes.getIfToBeProcessed(m);
                        if(geometry == null)
                            continue;
                        if(!geometry.isGeometric())
                            continue;

                        // If this Geometry is not local, skip it
                        if(!geometry.getSoNode().isLocal()){
                            System.out.println("MultiThreadScheduler - runPhysics(): skipping geometry (not local)");
                            continue;
                        }

                        //  If the Geometry is flagged as being on the scheduler
                        //Boolean s = false;
                        for(int i = 0; i < getRuns(); i++){
                            // If the Geometry is not on the local address, skip it
                            if(!Hosts.isOnLocalHost(geometry.getSoNode().getObjectRef().getPartitionId().getHost()))
                                continue;
                            //System.out.println("executed - " + m);

                            // Run the physics of the Geometry
                            geometry.runPhysics();
                        }

                    }
                    return false;
                }
            });
        }
        //	System.out.println("DONE");
    }

    private static void execute_PhysicsBasic(){
        if(!SolverManager.isSolverActive("physics"))
            return;
        //System.out.println( f*size + "\t" + (f+1)*size);
        for(int m = 0; m < getNodesToProcess().size(); m++){

            // Get the geometry
            Geometry geometry = (Geometry) nodes.getIfToBeProcessed(m);
            if(geometry == null)
                continue;
            if(!geometry.isGeometric())
                continue;

            // If this Geometry is not local, skip it
            if(!geometry.getSoNode().isLocal()){
                System.out.println("MultiThreadScheduler - runPhysics(): skipping geometry (not local)");
                OutD.println("this is not local doing it anyways " + geometry.getSoNode().getID());
                continue;
            }

            //  If the Geometry is flagged as being on the scheduler
            //Boolean s = false;
            for(int i = 0; i < getRuns(); i++){
                // If the Geometry is not on the local address, skip it
                if(!Hosts.isOnLocalHost(geometry.getSoNode().getObjectRef().getPartitionId().getHost())) continue;
                //System.out.println("executed - " + m);

                // Run the physics of the Geometry
                geometry.runPhysics();
            }

        }
    }

    /***************
     * APPLY THE PHYSICS
     **********************************/

    private static void execute_ApplyPhysicsCalculations(){
        final boolean physics_active = SolverManager.isSolverActive("physics");
        final int size = nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= nodes.size()) return false;
                        Geometry geometry = (Geometry) nodes.getIfToBeProcessed(m);
                        if(geometry == null)
                            continue;

                        if(physics_active)
                            geometry.applyPhysicsCalculations();
                        geometry.applyChangesOnChemicals();


                    }
                    return false;
                }
            });
        }

        if(World.getInstance().getDiffusionSolver() instanceof StaticField)
            return;

        final ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getLocalDiffusionNodes();
        final int size2 = diffusion_nodes.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                public boolean apply(){
                    TimeToken so = Timer.start("applydiffuse*");
                    for(int m = f * size2; m < (f + 1) * size2; m++){
                        if(m >= diffusion_nodes.size())
                            return false;
                        AbstractDiffusionNode diffusion_node = diffusion_nodes.get(m);
                        if(diffusion_node == null)
                            continue;
                        diffusion_node.applyCalculations();
                    }
                    Timer.stop(so);
                    return false;
                }
            });
        }
    }

    private static void execute_ApplyChangesBasic(){
        final boolean physics_active = SolverManager.isSolverActive("physics");
        for(int m = 0; m < getNodesToProcess().size(); m++){

            Geometry ps = (Geometry)nodes.getIfToBeProcessed(m);
            if(ps == null)
                continue;
            if(physics_active)
                ps.applyPhysicsCalculations();
            ps.applyChangesOnChemicals();
        }

        if(World.getInstance().getDiffusionSolver() instanceof StaticField)
            return;

        final ArrayList<AbstractDiffusionNode> temp = DiffusionNodeManager.getInstance().getLocalDiffusionNodes();
        final int size2 = temp.size() / binsize() + 1;
        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                public boolean apply(){
                    TimeToken so = Timer.start("applydiffuse*");
                    for(int m = f * size2; m < (f + 1) * size2; m++){
                        if(m >= temp.size()) return false;
                        AbstractDiffusionNode p = (AbstractDiffusionNode) temp.get(m);
                        if(p == null) continue;
                        p.applyCalculations();
                    }
                    Timer.stop(so);
                    return false;
                }
            });
        }

    }


    private static void execute_externalDiffusionReaction(){

        if(World.getInstance().getDiffusionSolver() instanceof StaticField)
            return;

        DiffusionNodeManager.getInstance().checkNeighbours();
        DiffusionNodeManager.getInstance().setToBeDiffused(World.getInstance().getChemicalMap().keySet());
        final ArrayList<AbstractDiffusionNode> temp = DiffusionNodeManager.getInstance().getLocalDiffusionNodes();
        final int size = temp.size() / binsize() + 1;

        for(int k = 0; k < binsize(); k++){
            final int f = k;
            CommandManager.addCommandToQueue(new AbstractComplexCommand<Integer>() {
                @Override
                public boolean apply(){
                    //						TimeToken so = Timer.start("phys1*");
                    for(int m = f * size; m < (f + 1) * size; m++){
                        if(m >= temp.size())
                            return false;
                        AbstractDiffusionNode p = temp.get(m);
                        if(p == null)
                            continue;
                        for(int i = 0; i < getRuns(); i++){
                            p.solve();
                        }


                    }
                    //						Timer.stop(so);
                    return false;
                }
            });
        }


    }


    private static void execute_externalDiffusionReactionBasic(){

        if(World.getInstance().getDiffusionSolver() instanceof StaticField)
            return;


        DiffusionNodeManager.getInstance().setToBeDiffused(World.getInstance().getChemicalMap().keySet());
        final ArrayList<AbstractDiffusionNode> temp = DiffusionNodeManager.getInstance().getLocalDiffusionNodes();
        for(int m = 0; m < temp.size(); m++){
            AbstractDiffusionNode p = temp.get(m);
            if(p == null) continue;
            p.solve();
        }
    }

    public static void Pause(boolean val){
        ThreadHandler.setPause(val);
    }

    private static boolean allServersReachedCurrentStage(long milies){
        for(String host : Hosts.getHosts()){
            if(!Hosts.isActive(host)) continue;

            SimulationState remote = SimulationState.getRemote(host);
            SimulationState local = SimulationState.getLocal();

            if(remote == null || remote.stage_counter < local.stage_counter){
                if(System.currentTimeMillis() - 4000 > milies){
                    milies = System.currentTimeMillis();
                    remote = new RequestStage().remoteExecuteAnswer(host);
                    SimulationState.put(host, remote);
                }
                return false;
            }
            //			ShowConsoleOutput.println(host+"got the same time as me");
        }
        return true;
    }


    private static int getRuns(){
        return 1;
    }


    public static void addGUI(iGUIFrame gui_frame){
        if(frames == null)
            frames = new ArrayList<>();
        frames.add(gui_frame);
    }
}


