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

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */
package cx3dp.spacialOrganisation;

import simbiotics.core.model.World;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.scheduler.MultiThreadScheduler;
import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.utilities.ArrayAccessHashTable;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.utils.tools.deserialisation.Installer;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SpaceNodeRegistry implements Serializable, CustomSerializable {
    private ConcurrentHashMap<ObjectReference, PhysicalNode> object_references = new ConcurrentHashMap<>(SimbioticsConfig.max_nodes_per_pm);

    static int counter = 0;
    int id;

    public SpaceNodeRegistry(){
        id = counter++;
    }

    public PhysicalNode resolve(ObjectReference key){
        return object_references.get(key);
    }

    public void register(final ObjectReference key, final PhysicalNode node){
        OptimisticExecuter.execute(new iToExecute() {

            public void execute(){
                PhysicalNode other_node = object_references.get(key);
                if(other_node == node)
                    return;
                object_references.put(key, node);
            }

            public boolean check(){
                return containsKey(key);
            }
        });

    }

    private void DebugShouldContain(ObjectReference key){
        if(!object_references.containsKey(key))
            System.out.println("SpaceNodeRegistry.DebugShouldContain() : Error! doeson't contain key!");

    }

    public void remove(final ObjectReference key){
        OptimisticExecuter.execute(new iToExecute() {

            public void execute(){
                object_references.remove(key);
            }

            public boolean check(){
                return !containsKey(key);
            }
        });

    }

	/*public void writelock()
    {
		objref.writeLock();
	}
	
	public void writeUnlock()
	{
		objref.writeUnlock();
	}*/

    public int count(){
        return object_references.size();
    }

    public Collection<PhysicalNode> getAll(){
        return object_references.values();
    }

    public ArrayList<ObjectReference> getAllObjectReferences(){
        return new ArrayList<>(object_references.keySet());
    }

    public boolean containsKey(ObjectReference ref){
        return this.object_references.containsKey(ref);
    }

    public void installLocaly(){

    }

    public void debug_checkforNull(){
        for(ObjectReference s : this.object_references.keySet()){
            if(this.object_references.get(s) == null){
                throw new RuntimeException("whoo why null?");
            }

        }
    }

    public void debug_checkifListcontained(iSpatialRepresentation list){
        Iterator iter = list.getIterator();
        iter.next();
        while(!iter.isAtEnd()){
            if(iter.isCurrentSane()){
                if(!object_references.containsKey(iter.getCurrent())){
                    throw new RuntimeException("this should be contained!");
                }
                if(object_references.get(iter.getCurrent()) == null){
                    throw new RuntimeException("this should not be null:-(!");
                }
            }
            iter.next();
        }


    }

    public void DebugCheckAllNodes_afterRemoval(){
        ArrayAccessHashTable nodes = MultiThreadScheduler.getNodesToProcess();

        for(ObjectReference s : this.object_references.keySet()){
            if(this.object_references.get(s) == null){
                if(nodes.containsKey(s.address)){
                    System.out.println("SpaceNodeRegsitryo.DebugCheckAllNodes_afterRemoval() : error should not exist anymore!");
                }
            }
        }
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        id = is.readInt();
        int object_references_size = is.readInt();
        for(int i = 0; i < object_references_size; i++){
            long obj_ref_address = is.readLong();
            long son_id = is.readLong();
            to_install.put(obj_ref_address, son_id);
        }
        Installer.toInstall(this);
    }



    private HashMap<Long, Long> to_install = new HashMap<>();

    public void install(){
        for(Map.Entry<Long, Long> node_ref : to_install.entrySet()){
            long obj_ref_address = node_ref.getKey();
            long son_id = node_ref.getValue();

            ObjectReference obj_ref = ORR.I().get(obj_ref_address);

            PhysicalNode node = null;
            for(PhysicalNode n : World.getInstance().getPhysicalNodes().getNodes()){
                if(n.getSoNode().getID() == son_id){
                    node = n;
                    break;
                }
            }

            if(node == null){
                System.out.println("SpaceNodeRegistry.deserialize() : Error! Could not find a PhysicalNode when loading.");
                return;
            }

            object_references.put(obj_ref, node);
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

        os.writeInt(id);
        os.writeInt(object_references.size());
        for(Map.Entry<ObjectReference, PhysicalNode> node_ref : object_references.entrySet()){
            os.writeLong(node_ref.getKey().address);
            os.writeLong(node_ref.getValue().getSoNode().getID());
        }
    }
}
