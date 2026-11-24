/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

package cx3dp.spacialOrganisation;


import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.VecT;
import cx3dp.gui.spacialOrganisation.WhatTheHellAreYouWaitingFor;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.physics.diffusion.DiffusionAddress;
import cx3dp.physics.diffusion.DiffusionMargin;
import cx3dp.simulation.SimulationState;
import cx3dp.spacialOrganisation.commands.CommandCollector;
import cx3dp.spacialOrganisation.commands.RemoteMarginBox;
import cx3dp.spacialOrganisation.commands.Remote_InsertBulk;
import cx3dp.utilities.HashT;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;


public class SingleRemotePartitionManager implements AbstractPartitionManager {

    private VecT<PhysicalNode> toinsert = new VecT<PhysicalNode>();
    private VecT<PhysicalBond> physicalBondToinsert = new VecT<PhysicalBond>();
    public HashT<Double, Slot> remoteNodesStaged = new HashT<Double, Slot>();
    private AtomicLong idgenerator = new AtomicLong();
    private Slot remoteNodes;
    private PartitionAddress address;
    private double laststage = 0;

    private transient ReadWriteLock lock = new ReentrantReadWriteLock();

    private HashT<Long, PhysicalNode> register;
    public HashT<Double, HashT<Long, PhysicalNode>> registerStaged = new HashT<Double, HashT<Long, PhysicalNode>>();

    public Collection<PhysicalNode> getPhysicalNodes(){
        return register.values();
    }

    public boolean prefetch(){
        double stage = SimulationState.getLocal().stage_counter;
        setPos();
        return setStage(stage);
    }

    private void setPos(){
        double[] c = SimulationState.getLocal().center;
        //double[] min = old double [] {-Double.MAX_VALUE,-Double.MAX_VALUE,-Double.MAX_VALUE};
        //double[] max = old double [] {Double.MAX_VALUE,Double.MAX_VALUE,Double.MAX_VALUE};
        double size = 2000;
        double[] min = new double[]{-size, -size, -size};
        double[] max = new double[]{size, size, size};
        if(address.getHost().equals(Hosts.getNextHost())){
            max[0] = c[0];
        }else if(address.getHost().equals(Hosts.getPrevHost())){
            min[0] = c[0];
        }
        address.setCorners(min, max);
    }


    public SingleRemotePartitionManager(String host){
        OutD.println("creating manager remote");
        double[] min = new double[]{-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        double[] max = new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        address = new PartitionAddress(host, (host.hashCode() * 10000000 - 1) % 997, min, max);
    }

    public ObjectReference generateObjectAddress(double[] coordinates){
        ObjectReference temp = new ObjectReference((address.address * 1000000) + idgenerator.incrementAndGet(), coordinates, address);
        //OutD.println("generatedObjectAdress "+temp.address,"yellow");
        if(ORR.I().contains(temp.address)){
            System.out.println("this must be null address already exists!");
        }
        ORR.I().put(temp);
        return temp;
    }

    public boolean insert(ObjectReference closepoint, ObjectReference toinsert, PhysicalNode n){

        if(n.getSoNode().getObjectRef().partition_id == address.address){
            System.out.println("this should not be moved!" + n.getSoNode().getObjectRef().partition_id);
        }

        n.removeLocally();
        n.getSoNode().remove();

        this.toinsert.add(n);

        addToMargin(n, toinsert);
        toinsert.setPartitionId(getAddress());
        //OutD.println("SingleRemote"+toinsert.address,"green");
        ORR.I().put(toinsert);

        return true;
    }

    public void addPysicalBond(PhysicalBond p){
        physicalBondToinsert.add(p);
    }

    public void searchNeigbours(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor){
        //throw old RuntimeException("searching only for local nodes!");
        System.out.println("SingleRemotePartitionManager.searchNeighbours() : Error! searching only for local nodes! doing it anyway though should not happen!!! tbh " + middle.address);
    }


    public void getAllInRangeOnThisManager(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor){
//		TimeToken t3 = Timer.start("searchremoteLock*");
        getLock().readLock().lock();
//		TimeToken t2 = Timer.start("searchremote*");
        if(remoteNodes != null){
            remoteNodes.searchRange(middle, radius, force_radius, visitor);
        }
//		Timer.stop(t2);
        getLock().readLock().unlock();
//		Timer.stop(t3);
    }

    @Override
    public int count(){
        return -1;
    }

    @Override
    public PartitionAddress getAddress(){
        return address;
    }

    @Override
    public ObjectReference move(ObjectReference ref, double[] new_coordinates){

        OutD.println("remote move try " + ref.address + " " + ref.partition_id);
        return ref;
    }

    public String getHost(){
        return address.getHost();
    }

    @Override
    public void remove(ObjectReference ref){

        OutD.println("remote REmove not possible doing it anyways");
    }


    /**
     * Recursively split the diffusion grid, 'i' times (thus i is the binary depth)
     **/
    public void introduceLayersToDepth(int i){
        if(i-- < 1)
            return;

        for(AbstractPartitionManager partition_manager : PartitionManagerResolver.I().getAllPartitions())
            partition_manager.split();

        introduceLayersToDepth(i);
    }

    @Override
    public VecT<PartitionManager> split(){
        throw new RuntimeException("this is not alowed remotley!");
    }


    @Override
    public PhysicalNode getPhysicalNode(ObjectReference ref){

        return register.get(ref.address);
    }

    @Override
    public void installLocaly(){

    }

    @Override
    public void removeLocaly(){
    }

    @Override
    public AbstractDiffusionNode getDiffusionNode(){
        throw new RuntimeException("this is not alowed remotley!");
    }

    @Override
    public void changeAddress(ArrayList<DiffusionAddress> adds){

    }

    public void applyCalculations(){
        //			for (PhysicalNode n: toinsert) {
        //				n.removeLocally();
        //			}
        Remote_InsertBulk c = new Remote_InsertBulk<Boolean>(address, toinsert, physicalBondToinsert, SimulationState.getLocal().stage_counter);

        String s = address.getHost();
        WhatTheHellAreYouWaitingFor.waitfor(s + " applycalc", "generating Bulk for " + s + " " + SimulationState.getLocal().stage_counter);
        CommandCollector.get(s).add(c);

        toinsert = new VecT<PhysicalNode>();
        physicalBondToinsert = new VecT<PhysicalBond>();
    }

    public void clearCash(){

    }


    public boolean containsOtherPartitons(){
        return false;
    }

    @Override
    public boolean shallIBeProcessed(ObjectReference objectRef){
        return true;
    }


    public void remotePhysicalNodeClear(){
    }

    public Collection<PhysicalNode> getNodes(){
        if(register == null){
            register = new HashT<Long, PhysicalNode>();
        }
        return register.values();
    }

    public void setRemoteNodes(Slot remotenodes, HashT<Long, PhysicalNode> register, double stage){
        //		ShowConsoleOutput.println("getInstance arrived!!!!"+stage+" "+this);
        synchronized(this){
            if(remotenodes == null){
                System.out.println("whoot it was null");
            }
            remoteNodesStaged.put(stage, remotenodes);
            if(register == null){
                System.out.println("whoot it was null");
            }
            registerStaged.put(stage, register);
        }
    }

    public String toString(){
        return this.address.getHost() + " remotehost";

    }

    public void update(double stage){
        OutD.println("set this stage" + stage + "");
        synchronized(this){
            this.remoteNodes = remoteNodesStaged.get(stage);
            if(remoteNodes == null){
                System.out.println("whoot it was null");
            }
            remoteNodesStaged.remove(stage);
            this.register = registerStaged.get(stage);
            if(register == null){
                System.out.println("whoot it was null");
            }
            register.remove(stage);
        }
    }

    public RemoteMarginBox<Boolean> getMarginBox(){
        RemoteMarginBox<Boolean> r = new RemoteMarginBox<Boolean>(register, laststage, address.getHost());
        r.prepareSend();
        return r;
    }

    public DiffusionMargin getDiffusionMargin(){
        DiffusionMargin r = new DiffusionMargin();
        r.tobesent = DiffusionNodeManager.getInstance().getAllLeavesOfHost(address.getHost());
        r.host = address.getHost();
        r.prepareSend();
        return r;
    }

    public boolean setStage(double stage){
        String key = this.toString();
        synchronized(this){


            if(!remoteNodesStaged.containsKey(stage)){
                String s = "waiting for" + stage + " " + this;
                for(Double d : remoteNodesStaged.keySet()){
                    s += "stage " + d + "countained!";
                }
                WhatTheHellAreYouWaitingFor.waitfor(key, s);
                return false;
            }
        }
        synchronized(this){
            remoteNodes = remoteNodesStaged.get(stage);
            if(remoteNodes == null){
                System.out.println("whoot it was null");
            }
            remoteNodesStaged.remove(stage);

            register = registerStaged.get(stage);
            if(register == null){
                System.out.println("whoot it was null");
            }
            registerStaged.remove(stage);
        }

        WhatTheHellAreYouWaitingFor.notAnymore(key);
        laststage = stage;
        return true;

    }

    public void addToMargin(PhysicalNode n, ObjectReference r){
        getLock().writeLock().lock();
        remoteNodes.insert(r);
        register.put(r.address, n);
        getLock().writeLock().unlock();
    }

    private ReadWriteLock getLock(){
        if(lock == null){
            synchronized(this){
                if(lock == null){
                    lock = new ReentrantReadWriteLock();
                }
            }

        }
        return lock;
    }

    public void setMin(double[] max, double[] min){
//		address.setCorners(max, min);
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
