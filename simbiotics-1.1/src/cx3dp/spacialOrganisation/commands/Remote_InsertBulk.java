/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation.commands;

import cx3dp.gui.simulation.OutD;
import cx3dp.utilities.Compressor;
import cx3dp.parallelization.ObjectHandler.commands.AbstractSimpleCommand;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.InsertionHandler;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.ORR;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionAddress;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.SingleRemotePartitionManager;
import cx3dp.utilities.HashT;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;

public class Remote_InsertBulk<T> extends AbstractSimpleCommand<ObjectReference> {
    /**
     *
     */
    private byte[] data;
    private static final long serialVersionUID = 55023711300408764L;
    private transient ArrayList<PhysicalNode> obs;
    private transient ArrayList<PhysicalNode> dependents = new ArrayList<PhysicalNode>();
    private transient HashT<Long, ObjectReference> ors = new HashT<Long, ObjectReference>();
    private transient HashT<Long, ObjectReference> orsdep = new HashT<Long, ObjectReference>();
    private transient ArrayList<PhysicalBond> physicalBondToinsert;
    private double stage;

    public Remote_InsertBulk(PartitionAddress p, ArrayList<PhysicalNode> obs, ArrayList<PhysicalBond> physicalBondToinsert, double stage){
        this.stage = stage;
        this.obs = obs;
        this.physicalBondToinsert = physicalBondToinsert;
        for(PhysicalNode n : obs){
            dependents.addAll(n.getDependingNodes());
            ors.put(n.getSoNode().getID(), n.getSoNode().getObjectRef());
        }

        for(PhysicalBond n : physicalBondToinsert){
            if(n.getFirstSoNode().isLocal()){
                dependents.add(n.getFirstPhysicalObject());
            }
            if(n.getSecondSoNode().isLocal()){
                dependents.add(n.getSecondPhysicalObject());
            }
        }


        for(PhysicalNode n : dependents){
            n.updateDependenciesIgnoreTimestep();
            orsdep.put(n.getSoNode().getID(), n.getSoNode().getObjectRef());
        }

        prepareSend();


    }

    private void prepareSend(){
        ByteArrayOutputStream o = new ByteArrayOutputStream(1000);
        DataOutputStream s = new DataOutputStream(o);
        ObjectOutputStream oos;
        try{
            oos = new ObjectOutputStream(s);
            oos.writeObject(dependents);
            oos.writeObject(obs);
            oos.writeObject(ors);
            oos.writeObject(orsdep);
            oos.writeObject(physicalBondToinsert);
            oos.close();
            s.close();
            o.close();
        }catch(IOException e){
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
        this.data = o.toByteArray();
        data = Compressor.compress2(data);
        if(data == null){
            OutD.println("data was null why", "pink");
        }

    }

    private void prepareApply(){
        data = Compressor.decompress2(data);
        ByteArrayInputStream o = new ByteArrayInputStream(data);
        DataInputStream s = new DataInputStream(o);
        ObjectInputStream ino;
        try{
            ino = new ObjectInputStream(s);
            dependents = (ArrayList<PhysicalNode>)ino.readObject();
            obs = (ArrayList<PhysicalNode>)ino.readObject();
            ors = (HashT<Long, ObjectReference>)ino.readObject();
            orsdep = (HashT<Long, ObjectReference>)ino.readObject();
            physicalBondToinsert = (ArrayList<PhysicalBond>)ino.readObject();
            ino.close();
            s.close();
            o.close();
        }catch(IOException e){
            // TODO Auto-generated catch block
            e.printStackTrace();
        }catch(ClassNotFoundException e){
            // TODO Auto-generated catch block
            e.printStackTrace();
        }

    }

    @Override
    public boolean apply(){
        prepareApply();
        return !InsertionHandler.addTobeInserted(this);
    }

    public boolean execute(){
//		TimeToken token = Timer.start("insert");
        World.getInstance().nodeListLock();

        for(PhysicalNode n : dependents){
            ObjectReference ref = orsdep.get(n.getSoNode().getID());
            SingleRemotePartitionManager pm = PartitionManagerResolver.I().getHostManager(client);
            ref.setPartitionId(pm.getAddress());
            OutD.println("Bulkinsert " + ref.address + " " + ref.partition_id, "red");
            ORR.I().put(ref);
            pm.addToMargin(n, ref);
        }


        for(PhysicalNode n : obs){
            ObjectReference ref = ors.get(n.getSoNode().getID());
            AbstractPartitionManager pm = PartitionManagerResolver.I().getByCoordinate(ref.getPosition());
            ref.setPartitionId(pm.getAddress());
            OutD.println("Bulkinsert " + ref.address + " " + ref.partition_id, "red");
            ORR.I().put(ref);

            if(pm instanceof PartitionManager){
//				ObjectReference ref2 = ORR.getInstance().get(ref.address);
//				ShowConsoleOutput.println("insert int n"+ref2.address+" "+PartitionManagerResolver.getInstance().resolve(ref2.partitionId).getAddress().getHost() +" "+ref2.partitionId,"green");
                pm.insert(null, ref, n);

//				ref2 = ORR.getInstance().get(ref.address);
                //	OutD.println("insert int n"+ref2.address+" "+PartitionManagerResolver.getInstance().resolve(ref2.partitionId).getAddress().getHost() +" "+ref2.partitionId,"green");
                n.installLocally();

            }else{
                ((SingleRemotePartitionManager)pm).addToMargin(n, ref);
                ref.setPartitionId(pm.getAddress());
                //		OutD.println("Bulkinsert2 "+ref.address,"yellow");
                ORR.I().put(ref);
                //		OutD.println("added change to margin"+ref.address,"green");
            }
        }
        World.getInstance().nodeListUnlock();

        for(PhysicalBond n : physicalBondToinsert){
            if(n.getFirstSoNode().isLocal()){
                n.getFirstPhysicalObject().addPhysicalBond(n);
            }
            if(n.getSecondSoNode().isLocal()){
                n.getSecondPhysicalObject().addPhysicalBond(n);
            }

        }


        for(PhysicalNode n : obs){
            n.updateDependenciesIgnoreTimestep();
        }


//		ShowConsoleOutput.println("end insert");
//		Timer.stop(token);
        return false;
    }

    public String toString(){
        return "objects " + this.obs.size() + " references ";
    }

    public double getStage(){

        return this.stage;
    }
}

