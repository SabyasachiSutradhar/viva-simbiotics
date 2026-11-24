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

import simbiotics.core.objects.PhysicalNode;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.Matrix;
import cx3dp.utilities.HashT;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.core.model.World;

import java.io.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class PartitionManagerResolver implements Serializable, CustomSerializable {


    private static PartitionManagerResolver current = new PartitionManagerResolver();
    private HashT<Long, PartitionManager> local_managers = new HashT<Long, PartitionManager>();
    private HashT<Long, SingleRemotePartitionManager> remote_managers = new HashT<Long, SingleRemotePartitionManager>();
    private ReadWriteLock managers_lock = new ReentrantReadWriteLock();
    private AbstractPartitionManager initial;


    //////////// MINE ///////////////
    public void findManager(ObjectReference object_reference){
        for(PartitionManager m : local_managers.values()){
            if(m.partition_address.containsCoordinates(object_reference.getPosition())){
                PhysicalNode node = m.registry.resolve(object_reference);
                m.insert(null, object_reference, node);
                return;
            }
        }
    }



    /////////////////////////////////////////////////////////////////
    /////////            Singleton pattern                 //////////
    /////////////////////////////////////////////////////////////////

    public PartitionManagerResolver(){
        current = this;
    }
    public static PartitionManagerResolver I(){
        return current;
    }



    /////////////////////////////////////////////////////////////////
    /////////        Create initial partition              //////////
    /////////////////////////////////////////////////////////////////

    public AbstractPartitionManager createInitialPartitionManager(double size){
        return createInitialPartitionManager(new double[]{-size, -size, -size}, new double[]{size, size, size});
    }

    public AbstractPartitionManager createInitialPartitionManager(double[] upper_left_front, double[] lower_right_back){
        PartitionManager partition_manager = new PartitionManager(new PartitionAddress(Hosts.getLocalHost(), upper_left_front, lower_right_back));
        installDiffusionNodeIntoPartitionManager(upper_left_front, lower_right_back, partition_manager);
        addLocalPartition(partition_manager);
        if(local_managers.size() == 0)
            throw new RuntimeException("PartitionManagerResolver.createInitialPartitionManager() : Error! adding pm failed!");
        return initial = local_managers.get(partition_manager.getAddress().address);
    }

    public void installDiffusionNodeIntoPartitionManager(double[] upper_left_front, double[] lower_right_back, PartitionManager partition_manager){
        AbstractDiffusionNode diffusion_node = new DiffusionNode(upper_left_front, lower_right_back);
        DiffusionNodeManager.getInstance().addDiffusionNode(diffusion_node);
        partition_manager.setDiffusionNodeAddress(diffusion_node);
    }

    public void addLocalPartition(PartitionManager partition_manager){
        managers_lock.writeLock().lock();
        local_managers.put(partition_manager.getAddress().address, partition_manager);
        managers_lock.writeLock().unlock();
    }

    public AbstractPartitionManager createPartitionManager(double[] upper_left_front, double[] lower_right_back, long parent_id, int child_id, AbstractDiffusionNode diffusion_node){
        PartitionAddress partition_address = new PartitionAddress(Hosts.getLocalHost(), parent_id, child_id, upper_left_front, lower_right_back);
        PartitionManager partition = new PartitionManager(partition_address);
        partition.setDiffusionNodeAddress(diffusion_node);
        managers_lock.writeLock().lock();
        local_managers.put(partition_address.address, partition);
        managers_lock.writeLock().unlock();
        return local_managers.get(partition_address.address);
    }



    /////////////////////////////////////////////////////////////////
    /////////        Get partition manager                 //////////
    /////////////////////////////////////////////////////////////////

    public AbstractPartitionManager getByCoordinate(double[] position){
        managers_lock.readLock().lock();
        AbstractPartitionManager partition_manager = getLocalPartitionManagerAt(position);
        if(partition_manager == null)
            partition_manager = getRemotePartitionManagerAt(position);
        managers_lock.readLock().unlock();
        return partition_manager;
    }

    public AbstractPartitionManager getLocalPartitionManagerAt(double[] position){
        for(AbstractPartitionManager partition_manager : local_managers.values())
            if(partition_manager.getAddress().containsCoordinates(position))
                return partition_manager;
        return null;
    }

    public AbstractPartitionManager getRemotePartitionManagerAt(double[] position){
        for(AbstractPartitionManager partition_manager : remote_managers.values())
            if(partition_manager.getAddress().containsCoordinates(position))
                return partition_manager;
        return null;
    }

    public AbstractPartitionManager resolve(long a){
        if(local_managers.containsKey(a))
            return local_managers.get(a);
        return remote_managers.get(a);
    }

    public boolean isLocal(long a){
        if(local_managers.containsKey(a))
            return true;
        return false;
    }

    public boolean isRemote(long a){
        return !isLocal(a);
    }

    public AbstractPartitionManager resolve(PartitionAddress a){
        if(local_managers.containsKey(a.address))
            return local_managers.get(a.address);
        return remote_managers.get(a.address);
    }

    public AbstractPartitionManager local(){
        AbstractPartitionManager pm = null;
        managers_lock.readLock().lock();
        for(AbstractPartitionManager d : local_managers.values())
            pm = d;
        managers_lock.readLock().unlock();
        return pm;
    }

    public int getTotalLocalObjectsCount(){
        int count = 0;
        managers_lock.readLock().lock();
        for(AbstractPartitionManager d : local_managers.values())
            count += d.count();
        managers_lock.readLock().unlock();
        return count;
    }

    public boolean checkNSplit(int max_count){
        boolean has_split = false;
        ArrayList<PartitionManager> partition_manager_list = new ArrayList<PartitionManager>(local_managers.values());
        for(PartitionManager partition_manager : partition_manager_list){
            if(partition_manager.count() > max_count){
                World.getInstance().nodeListLock();
                for(PartitionManager e : partition_manager_list)
                    e.split();
                has_split = true;
                World.getInstance().nodeListUnlock();
            }
        }
        return has_split;
    }

    public void split(int node_depth){

        int n = 0;
        while(n++ < node_depth){
            ArrayList<PartitionManager> partition_manager_list = new ArrayList<PartitionManager>(local_managers.values());
            for(PartitionManager partition_manager : partition_manager_list)
                partition_manager.split();
        }
    }


    public void remove(AbstractPartitionManager partitionManager){
        managers_lock.writeLock().lock();
        local_managers.remove(partitionManager.getAddress().address);
        managers_lock.writeLock().unlock();

    }

    public void addPartitionManager(PartitionManager partitionManager){
        managers_lock.writeLock().lock();
        local_managers.put(partitionManager.getAddress().address, partitionManager);
        managers_lock.writeLock().unlock();
        partitionManager.installLocaly();

    }

    public void addPartitionManager(SingleRemotePartitionManager partitionManager){
        partitionManager.installLocaly();
        managers_lock.writeLock().lock();
        remote_managers.put(partitionManager.getAddress().address, partitionManager);
        managers_lock.writeLock().unlock();
    }


    public ArrayList<PartitionManager> getLocalPartitions(){
        managers_lock.readLock().lock();
        ArrayList<PartitionManager> pms = new ArrayList<PartitionManager>(local_managers.values());
        managers_lock.readLock().unlock();
        return pms;
    }

    public ArrayList<AbstractPartitionManager> getAllPartitions(){
        managers_lock.readLock().lock();
        ArrayList<AbstractPartitionManager> pms = new ArrayList<AbstractPartitionManager>(local_managers.values());
        pms.addAll(remote_managers.values());
        managers_lock.readLock().unlock();
        return pms;
    }

    public ArrayList<PartitionAddress> getLocalPartitionAddresses(){
        ArrayList<PartitionAddress> pta = new ArrayList<PartitionAddress>();
        managers_lock.readLock().lock();
        for(AbstractPartitionManager d : local_managers.values()){
            pta.add(d.getAddress());
        }
        managers_lock.readLock().unlock();
        return pta;
    }


    public void clearCashes(){
        managers_lock.readLock().lock();
        for(PartitionManager d : local_managers.values()){
            d.clearCash();
        }
        //		for (RemotePartitionManager d : remotemanagers.values()) {
        //			d.clearCash();
        //		}
        managers_lock.readLock().unlock();
    }


    public Collection<SingleRemotePartitionManager> getRemotePartitions(){
        return remote_managers.values();
    }


    public boolean containsHostManager(String host){
        long code = (host.hashCode() * 10000000 - 1) % 997;
        return remote_managers.containsKey(code);
    }

    public SingleRemotePartitionManager getHostManager(String host){
        managers_lock.readLock().lock();
        long code = (host.hashCode() * 10000000 - 1) % 997;
        if(!remote_managers.containsKey(code)){
            SingleRemotePartitionManager spm = new SingleRemotePartitionManager(host);
            OutD.println(spm.getAddress().address - code + "generated address vs real" + (host.hashCode() * 10000000 - 1) + "host " + host);
            remote_managers.put(spm.getAddress().address, spm);
        }
        managers_lock.readLock().unlock();
        return remote_managers.get(code);
    }

    public ArrayList<PartitionAddress> getAllPartitionAddresses(){
        ArrayList<PartitionAddress> pta = new ArrayList<PartitionAddress>();
        managers_lock.readLock().lock();
        for(AbstractPartitionManager d : local_managers.values()){
            pta.add(d.getAddress());
        }
        managers_lock.readLock().unlock();
        return pta;
    }


    public AbstractPartitionManager resolve(ObjectReference obj_ref){
/*
        AbstractPartitionManager pm = null;
        pm = resolve(re.partition_id);
        int i = 1000;
        while(pm == null){
            i--;
            if(i == 0){
                SimulationState st = SimulationState.getLocal();
                throw new PMNotFoundException();
            }
            re = ORR.I().get(re.address);
            pm = resolve(re.partition_id);
            try{

                System.out.println("WHAT>?? WHY???");
                Thread.sleep(0);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
        }
        return pm;*/
        return resolve(obj_ref.partition_id);
    }


    public boolean containsLocalPartition(long partitionId){
        boolean b = this.local_managers.containsKey(partitionId);
        return b;
    }


    public void debug_print(){
        OutD.println("PartitionManagerResolver.print()");
        managers_lock.readLock().lock();
        for(AbstractPartitionManager d : local_managers.values()){
            OutD.println(d.getAddress().address + " :: " + d);
        }

        managers_lock.readLock().unlock();
    }

    public void debug_showCurrentIDs(){
        for(AbstractPartitionManager p : this.local_managers.values()){
            OutD.println("Manager id:" + p.getAddress().address);
        }

    }

    public void findCenter(){
        double[] temp = new double[]{0, 0, 0};
        for(PartitionAddress pm : getLocalPartitionAddresses())
            temp = Matrix.add(temp, pm.getCenter());

        SimulationState.getLocal().center = Matrix.scalarMult(1.0 / getLocalPartitionAddresses().size(), temp);

    }

    public ArrayList<PhysicalNode> getAllPhysicalNodes(){
        ArrayList<PhysicalNode> nodes = new ArrayList<>();

        for(PartitionManager partition_manager : local_managers.values())
            for(PhysicalNode node : partition_manager.getPhysicalNodes())
                nodes.add(node);

        for(SingleRemotePartitionManager partition_manager : remote_managers.values())
            for(PhysicalNode node : partition_manager.getPhysicalNodes())
                nodes.add(node);

        return nodes;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

        long initial_address = is.readLong();
        int num_of_local_managers = is.readInt();
        for(int i = 0; i < num_of_local_managers; i++){
            PartitionAddress partition_address = new PartitionAddress();
            partition_address.deserialize(is);
            PartitionManager partition_manager = new PartitionManager(partition_address);
            partition_manager.deserialize(is);
            local_managers.put(partition_address.address, partition_manager);
        }

        int num_of_remote_managers = is.readInt();
        for(int i = 0; i < num_of_remote_managers; i++){
            PartitionAddress partition_address = new PartitionAddress();
            partition_address.deserialize(is);
            SingleRemotePartitionManager remote_partition_manager = new SingleRemotePartitionManager(is.readUTF());
            remote_partition_manager.deserialize(is);
            remote_managers.put(partition_address.address, remote_partition_manager);
        }

        for(PartitionManager pm : local_managers.values()){
            if(pm.getAddress().address == initial_address)
                initial = pm;
        }

        if(initial == null){
            for(AbstractPartitionManager pm : remote_managers.values()){
                if(pm.getAddress().address == initial_address)
                    initial = pm;
            }
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

        os.writeLong(initial.getAddress().address);
        os.writeInt(local_managers.size());
        for(AbstractPartitionManager pm : local_managers.values()){
            pm.getAddress().serialize(os);
            pm.serialize(os);
        }

        os.writeInt(remote_managers.size());
        for(SingleRemotePartitionManager pm : remote_managers.values()){
            pm.getAddress().serialize(os);
            os.writeUTF(pm.getHost());
            pm.serialize(os);
        }
    }

    public AbstractPartitionManager getInitialPartitionManager(){
        return initial;
    }
}
