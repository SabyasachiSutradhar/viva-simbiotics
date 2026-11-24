/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */

package cx3dp.spacialOrganisation;

import simbiotics.plugs.base.Exporter;
import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.gui.simulation.OutD;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.utilities.HashT;
import cx3dp.utilities.RingBuffer;

import java.io.Serializable;


public class ORR implements Serializable {

    private static ORR current = new ORR();

    public static ORR I(){
        return current;
    }

    public static void SetI(ORR m){
        ORR.current = m;
    }


    private HashT<Long, ObjectReference> object_references = new HashT<>(SimbioticsConfig.max_nodes_per_pm);

    public void put(ObjectReference obj_ref_new){

        ObjectReference obj_ref_existing = object_references.get(obj_ref_new.address);

        if(obj_ref_existing == null){
            object_references.writeLock();
            object_references.put(obj_ref_new.address, obj_ref_new);
            object_references.writeUnlock();
            obj_ref_existing = object_references.get(obj_ref_new.address);
        }

        synchronized(obj_ref_existing){
            obj_ref_existing.partition_id = obj_ref_new.partition_id;
            obj_ref_existing.setPosition(obj_ref_new.getPosition());
            AbstractPartitionManager partition_manager = PartitionManagerResolver.I().getByCoordinate(obj_ref_existing.getPosition());
            if(partition_manager == null)
                System.out.println("ORR.put() : Can't find partition manager for position: {" + Exporter.formatDoubleArray(obj_ref_existing.getPosition()) + "}");

            PartitionAddress partition_address = partition_manager.getAddress();
            if(!partition_address.containsCoordinates(obj_ref_existing.getPosition()))
                System.out.println("ORR.put() : Error! The partition address doesn't contain the object reference positions" +
                        "\nExisting: [partition id = " + obj_ref_existing.partition_id + "][position = " + Exporter.formatDoubleArray(obj_ref_existing.getPosition()) + "]" +
                        "\nNew:      [partition id = " + obj_ref_new.partition_id + "][position = " + Exporter.formatDoubleArray(obj_ref_new.getPosition()) + "]");

        }
    }

    public ObjectReference get(long address){
        ObjectReference obj_ref = object_references.get(address);
        if(obj_ref == null){
            System.out.println("ORR.get() : Error! Object reference was null, now locking and trying to get again.");
            object_references.writeLock();
            obj_ref = object_references.get(address);
            object_references.writeUnlock();
            if(obj_ref == null)
                System.out.println("ORR.get() : Error! Still null! 'get' is returning a null object reference for address ["+address+"].");
        }
        return obj_ref;
    }

    public boolean contains(Long a){
        return object_references.containsKey(a);
    }


    public void debug_anyContainingPartitionManager(PartitionManager partitionManager){
        for(Long a : object_references.keySet()){
            ObjectReference r = object_references.get(a);
            if(r.partition_id == partitionManager.partition_address.address){
                throw new RuntimeException();
            }
        }

    }

    public void debug_checkConsisitency(){
        for(Long a : object_references.keySet()){
            ObjectReference r = object_references.get(a);
            PartitionAddress partitionid = null;
            try{
                partitionid = r.getPartitionId();
            }catch(NullPointerException e){
                PartitionManagerResolver.I().debug_print();
            }
            AbstractPartitionManager m = PartitionManagerResolver.I().resolve(partitionid);
            if(m == null){
                System.out.println("no pm " + m);
            }
            PhysicalNode temp = m.getPhysicalNode(r);
            if(temp == null){
                System.out.println("no physicalnode " + r.address);
            }
        }
        //		for (PhysicalNode n : World.getInstance().getPhysicalNodeList()) {
        //			n.getUsedRefs();
        //		}

    }

    public void debug_print(){
        for(Long a : object_references.keySet()){
            ObjectReference r = object_references.get(a);
            OutD.println(r.address + " on " + r.partition_id);
        }

    }

    public void debug_checkConsisitencyWithfetching(){
        //		VecT<Long> os = old VecT<Long>(ors.keySet());
        //		for (Long a: os) {
        //			ObjectReference r = ors.get(a);
        //			PhysicalNode temp =  PartitionManagerResolver.getInstance().resolve(r).getPhysicalNode(r);
        //		}


    }

    public static void addHistory(ObjectReference r, String ts){
        //ORR.current.get(r.address).getHistory().add(ts);
    }

    public static void printout(long l){
        OutD.println("writing out " + l);
        RingBuffer<String> p = ObjectReference.getAllHistory().get(l);
        if(p == null){
            OutD.print("not found l's");
        }else{
            for(int i = 0; i < p.length(); i++){
                String s = p.get(i);
                OutD.println(s);
            }
        }
    }
}
