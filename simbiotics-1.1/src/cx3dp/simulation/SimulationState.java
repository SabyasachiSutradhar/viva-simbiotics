/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.simulation;

import cx3dp.parallelization.communication.SimulationStateManager;
import cx3dp.parallelization.communication.ISimulationState;
import cx3dp.utilities.export.IExporter;

import java.util.Vector;

public class SimulationState implements ISimulationState {

    public static int totalGlobalObjectCount;

    public int totalObjectCount;
    public double stage_counter = 0;
    public int cycle_counter = 0;
    public double simulation_time = 0;
    public double avproessingTime_in_ms = 0;
    public double sendcount = 0;
    public double recivecount = 0;
    public int balanceRound = 10;
    public int saveround = 49;
    public double[] center = new double[]{0, 0, 0};

    public boolean artificialWallsForSpheres = false;
    public boolean artificialWallsForCylinders = false;
    public double[] min_boundary = new double[]{-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
    public double[] max_boundary = new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
    public double[][] boundaries;
    public Vector<IExporter> exporters = new Vector<IExporter>();


    //	public String nexthosts;
    //	public String prevhost;


    private transient double[] tempwaittime = new double[balanceRound - 1];
    private int i = 0;


    public void setProcessingTime(double waittime){
        getTempwaittime()[i++ % getTempwaittime().length] = waittime;
        double temp = 0;
        for(double d : getTempwaittime()){
            temp += d;

        }
        avproessingTime_in_ms = temp / getTempwaittime().length;
    }


    public void apply(){
        SimulationState local = getLocal();
        local.stage_counter = stage_counter;
        local.cycle_counter = cycle_counter;
        local.simulation_time = simulation_time;
        local.balanceRound = balanceRound;
        local.saveround = saveround;
        local.artificialWallsForSpheres = artificialWallsForSpheres;
        local.artificialWallsForCylinders = artificialWallsForCylinders;
        local.min_boundary = min_boundary.clone();
        local.max_boundary = max_boundary.clone();
        local.exporters = exporters;
        tempwaittime = new double[balanceRound - 1];
    }

    public static SimulationState getLocal(){
        if(SimulationStateManager.localSimulationState == null)
            SimulationStateManager.localSimulationState = new SimulationState();
        return (SimulationState) SimulationStateManager.localSimulationState;
    }

    public static SimulationState getRemote(String host){
        return (SimulationState) SimulationStateManager.simulationStates.get(host);
    }

    public static void put(String client, SimulationState d){
        SimulationStateManager.simulationStates.put(client, d);
    }

    public static int getTotalGlobalNodeCount(){
        return totalGlobalObjectCount;
    }


    public SimulationState getCopy(){
        SimulationState s = new SimulationState();
        s.totalObjectCount = totalObjectCount;
        s.stage_counter = stage_counter;
        s.cycle_counter = cycle_counter;
        s.simulation_time = simulation_time;
        s.balanceRound = balanceRound;
        s.saveround = saveround;
        s.avproessingTime_in_ms = avproessingTime_in_ms;
        s.sendcount = sendcount;
        s.recivecount = recivecount;
        s.artificialWallsForSpheres = artificialWallsForSpheres;
        s.artificialWallsForCylinders = artificialWallsForCylinders;
        s.min_boundary = min_boundary.clone();
        s.max_boundary = max_boundary.clone();
        s.exporters = exporters;


        //		s.prevhost = this.prevhost;
        //		s.nexthosts = this.nexthosts;
        return s;
    }


    public void clearAverageTime(){
        setTempwaittime(new double[balanceRound - 1]);
    }


    private void setTempwaittime(double[] tempwaittime){
        this.tempwaittime = tempwaittime;
    }


    private double[] getTempwaittime(){
        if(tempwaittime == null){
            tempwaittime = new double[balanceRound - 1];
        }
        return tempwaittime;
    }


}
