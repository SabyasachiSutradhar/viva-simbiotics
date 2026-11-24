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
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.Matrix;
import cx3dp.parallelization.communication.Hosts;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.physics.diffusion.DiffusionAddress;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.core.scheduler.MultiThreadScheduler;
import cx3dp.utilities.ArrayAccessHashTable;
import cx3dp.utilities.HashT;
import simbiotics.core.model.World;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicLong;


public class PartitionManager implements AbstractPartitionManager {

    public static final long serialVersionUID = -8470577077069094084L;
    public static AtomicLong id_generator = new AtomicLong();

    public SpaceNodeRegistry registry;
    public iSpatialRepresentation list;
    public PartitionAddress partition_address;
    public DiffusionAddress diffusion_node_address;

    /**
     * Constructors
     **/
    public PartitionManager(PartitionAddress address){
        this.partition_address = address;
    }

    /**
     * Initialise this partition manager
     **/
    private synchronized void init(){
        if(isInitialized())
            return;

        //adjustSlotResolution();

        list = new Slot(partition_address.getUpperLeftCornerFront(), partition_address.getLowerRightCornerBack(), SimbioticsConfig.slot_resolution);
        registry = new SpaceNodeRegistry();
    }

    public void adjustSlotResolution(){
        double x = partition_address.getUpperLeftCornerFront()[0] * 2;
        double y = partition_address.getUpperLeftCornerFront()[1] * 2;
        double z = partition_address.getUpperLeftCornerFront()[2] * 2;

        double min = SimbioticsConfig.min_slot_size;

        double n_x = x / min;
        double n_y = y / min;
        double n_z = z / min;

        int n = (int) Math.ceil(Math.max(n_x, Math.max(n_y, n_z)));

        System.out.println("PartitionManager.adjustSlotResolution () : Resolution set to [" + n + "]");
        SimbioticsConfig.slot_resolution = n;
    }

    /**
     * Insert an object into this Partition via its object reference and physical node
     **/
    public boolean insert(ObjectReference closepoint, ObjectReference object_reference, PhysicalNode node){

        // if the object reference position is on this partition, insert it
        if(partition_address.containsCoordinates(object_reference.getPosition())){
            object_reference.setPartitionId(partition_address);
            ORR.I().put(object_reference);
            ORR.addHistory(object_reference, "inserting into " + partition_address.address);

            // lock the ORR reference to the 'object reference' we are inserting
            synchronized(ORR.I().get(object_reference.address)){
                insertTogether(closepoint, object_reference, node);
            }
        }

        // else resolve the partition to insert into via the object reference's position
        else{
            AbstractPartitionManager pm = PartitionManagerResolver.I().getByCoordinate(object_reference.getPosition());
            if(pm == null)
                return false;
            if(pm.getAddress().address == getAddress().address)
                return false;
            pm.insert(null, object_reference, node);
        }

        return true;
    }

    /**
     * generate an object reference at a given position
     **/
    public ObjectReference generateObjectAddress(double[] coordinates){
        ObjectReference obj_ref = new ObjectReference((partition_address.address * 1000000) + id_generator.incrementAndGet(), coordinates, partition_address);
        ORR.I().put(obj_ref);
        return obj_ref;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////		Neighbours 					////////////////////
    ////////////////////////////////////////////////////////////////////////

    /**
     * Get the physical nodes in this partition
     **/
    public synchronized Collection<PhysicalNode> getPhysicalNodes(){
        if(registry == null)
            return null;
        return registry.getAll();
    }

    /**
     * Get all physical nodes in this partition which are in max_range of the search radius
     **/
    public void getAllInRangeOnThisManager(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor){
        if(!isInitialized()){
            init();
        }

        if(partition_address == null){
            System.out.println("PartitionManager.getAllInRangeOnThisManager() : Error - partition address was null at position [" + Exporter.formatDoubleArray(middle.getPosition()) + "]");
            return;
        }

        if(partition_address.intersectsWithSphere(middle.getPosition(), radius))
            list.searchRange(middle, radius, force_radius, visitor);

    }

    /**
     * Get neighbouring objects
     **/
    public void searchNeigbours(ObjectReference middle, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor){

        // get all neighbouring physical nodes on this manager
        getAllInRangeOnThisManager(middle, radius, force_radius, visitor);

        // if the geometry is fully enclosed in this partition (its radius + neighbour radius is completely contained within this cuboid) then don't search neighbours
        if(partition_address.encloses(middle.getPosition(), radius))
            return;

        // safety check: make sure that neighbour partitions are updated
        if(searchpartitions == null)
            gatherImportantLocalNeighbours();

        // get all neighbouring physical nodes on local partitions
        for(PartitionManager p : searchpartitions)
            p.getAllInRangeOnThisManager(middle, radius, force_radius, visitor);

        // get all neighbouring physical nodes on remote partitions
        for(SingleRemotePartitionManager p : PartitionManagerResolver.I().getRemotePartitions())
            p.getAllInRangeOnThisManager(middle, radius, force_radius, visitor);

    }


    public void checkDiffusionHirarchie(){
        DiffusionNodeManager.getInstance().getDiffusionNode(diffusion_node_address).checkDiffusionHirarchie();
    }


    @Override
    public int count(){
        if(!isInitialized()) return 0;
        return list.count();
    }

    @Override
    public PartitionAddress getAddress(){
        return partition_address;
    }

    @Override
    public ObjectReference move(ObjectReference ref, double[] new_coordinates){
        if(getAddress().containsCoordinates(new_coordinates)){
            ORR.addHistory(ref, "move no change partition " + this.partition_address.address);
            ref = moveTogether(ref, new_coordinates);
        }else{

            init();
            ORR.addHistory(ref, "move to another partition " + partition_address.address);
            ObjectReference lockref = ORR.I().get(ref.address);
            synchronized(lockref){
                if(!registry.containsKey(ref)){
                    OutD.println("PartitionManager.move(x, y): error!");
                    registry.containsKey(ref);
                }
            }

            ObjectReference old = ref.getCopy();
            AbstractPartitionManager newplace = PartitionManagerResolver.I().getByCoordinate(new_coordinates);
            if(newplace == null){
                ref = moveTogether(ref, new_coordinates);
                return ref;

            }
            if(newplace.getAddress().address == partition_address.address) throw new RuntimeException();

            ref = new ObjectReference(old.address, new_coordinates.clone(), newplace.getAddress());
            newplace.insert(null, ref, registry.resolve(ref));
            this.remove(old);
        }
        return ref;
    }


    @Override
    public void remove(ObjectReference ref){
        ObjectReference lockref = ORR.I().get(ref.address);
        synchronized(lockref){
            removeTogether(ref);
        }
    }


    private void removeTogether(ObjectReference ref){
        init();
        DebugCheckSameContents(ref, "remove");
        list.remove(ref);
        registry.remove(ref);
        DebugCheckSameContents(ref, "remove");

    }

    private void insertTogether(ObjectReference closePoint, ObjectReference obj_ref, PhysicalNode node){
        init();
        DebugCheckSameContents(obj_ref, "insert");
        list.insertNode(closePoint, obj_ref);
        registry.register(obj_ref, node);
        DebugCheckSameContents(obj_ref, "insert");

    }

    private ObjectReference moveTogether(ObjectReference ref, double[] new_coordinates){
        init();
        DebugCheckSameContents(ref, "move");
        ObjectReference ref2 = list.move(ref, new_coordinates);
        PhysicalNode n = registry.resolve(ref2);
        registry.register(ref2, n);
        DebugCheckSameContents(ref, "move");
        return ref2;
    }

    public static ArrayList<ObjectReference> OBJECTS = new ArrayList<>();
    public static ArrayList<ObjectReference> OBJECTS2 = new ArrayList<>();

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

    public ArrayList<PartitionManager> split(){
        ArrayList<PartitionManager> new_managers = new ArrayList<>();
        String temp = "";
        try{
            getDiffusionNode().introduceLayersToDepth(1);
        }catch(Exception e){
            System.out.println("PartitionManager.split() : Error! There was a problem splitting the partitions. See error below:\n\n");
            System.err.println("PartitionManager.split() : Error! There was a problem splitting the partitions. See error below:\n\n");
            System.out.println(e.getStackTrace());
            System.err.println(e.getStackTrace());
            new_managers.add(this);
            return new_managers;
        }

        int children = World.getInstance().getPhysicsSolver().is2D() ? 4 : 8;

        for(int child_id = 0; child_id < children; child_id++){
            AbstractDiffusionNode diffusion_node = getDiffusionNode().getSubNode(child_id);
            PartitionManager p = (PartitionManager) PartitionManagerResolver.I().createPartitionManager(
                    diffusion_node.getAddress().getUpperLeftCornerFront().clone(),
                    diffusion_node.getAddress().getLowerRightCornerBack().clone(),
                    partition_address.address,
                    child_id,
                    diffusion_node
            );
            new_managers.add(p);
            temp += p.partition_address.address + ",";

        }

        PartitionManagerResolver.I().remove(this);


        if(!isInitialized())
            return new_managers;

        if(list.count() != registry.count())
            System.out.println("PartitionManager.split(): List count is not the same as the registry count!");

        int counter = 0;

        Iterator iter = getIterator();
        iter.next();
        while(!iter.isAtEnd()){

            ObjectReference object_reference = iter.getCurrent();
            synchronized(OBJECTS){
                for(ObjectReference x : OBJECTS){
                    if(x.address == object_reference.address)
                        OBJECTS2.add(x);
                }
            }
            boolean t = false;

            for(PartitionManager m : new_managers){
                if(m.partition_address.containsCoordinates(object_reference.getPosition())){
                    counter++;

                    if(registry.resolve(object_reference) == null)
                        System.out.println("PartitionManager.split() : can not update object ref as can't find associated node");

                    PhysicalNode node = registry.resolve(object_reference);
                    m.insert(null, object_reference, node);
                    t = true;

                    break;
                }
            }

            if(partition_address.address == ORR.I().get(object_reference.address).address){
                System.out.println("PartitionManager.split() : weird error (line 292)");
                throw new RuntimeException("wrong placed");
            }

            if(!t){
                System.out.println("PartitionManager.split(): error three! - we have not found!!!!");
                if(partition_address.containsCoordinates(object_reference.getPosition()))
                    System.out.println("PartitionManager.split(): error two!");
                OutD.println(object_reference);
                OutD.println();
                OutD.println("my addr" + partition_address + " contains " + partition_address.containsCoordinates(object_reference.getPosition()));
                for(PartitionManager m : new_managers) OutD.println(m.partition_address);
            }
            iter.next();
        }
        if(counter != list.count()){
            System.out.println("PartitionManager.split(): Not copied all of the list (" + counter + "/" + list.count() + ")");
            System.err.println("PartitionManager.split(): Not copied all of the list (" + counter + "/" + list.count() + ")");
        }

        if(OBJECTS.size() - OBJECTS2.size() != 0){
            System.out.println("PartitionManager.split() : Error! [" + (OBJECTS.size() - OBJECTS2.size()) + "] objects not designated a new partition");
            System.err.println("PartitionManager.split() : Error! [" + (OBJECTS.size() - OBJECTS2.size()) + "] objects not designated a new partition");
        }

        int first = 0;
        for(PartitionManager partition_manager : new_managers){
            first += partition_manager.count();
            AbstractPartitionManager temps = PartitionManagerResolver.I().resolve(partition_manager.partition_address.address);

            System.out.println("PartitionManager.split() : address = " + partition_manager.partition_address.address);

            if(temps == null)
                System.out.println("PartitionManager.split(): Error when splitting...");
        }

        if(counter != first){
            System.out.println("PartitionManager.split(): the counters are not the same!!!");
            System.out.println("PartitionManager.split(): the counters are not the same!!!");
        }

        registry = new SpaceNodeRegistry();
        list = new Slot(partition_address.getUpperLeftCornerFront(), partition_address.getLowerRightCornerBack(), SimbioticsConfig.slot_resolution);

        System.out.println("PartitionManager.split() : DONE! [# of partitions = "+PartitionManagerResolver.I().getLocalPartitionAddresses().size()+"]");
        return new_managers;
    }


    public Iterator getIterator(){
        if(!isInitialized()) return null;
        return list.getIterator();
    }

    public void setDiffusionNodeAddress(AbstractDiffusionNode diffusionnode){
        this.diffusion_node_address = diffusionnode.getAddress();
    }


    public void generateSendToRemote(HashT<String, HashT<Long, PhysicalNode>> sendToRemote){
        if(!isInitialized())
            return;
        for(PhysicalNode n : registry.getAll()) n.checkNeighbors(sendToRemote, partition_address.getHost());
    }


    @Override
    public PhysicalNode getPhysicalNode(ObjectReference ref){
        if(!isInitialized())
            return null;
        return registry.resolve(ref);
    }

    @Override
    public void removeLocaly(){
        if(!isInitialized())
            return;
        for(PhysicalNode p : registry.getAll())
            if(p != null)
                p.removeLocally();
    }

    @Override
    public void installLocaly(){
        this.partition_address.setHost(Hosts.getLocalHost());
        this.diffusion_node_address.setHost(Hosts.getLocalHost());
        if(isInitialized()){
            synchronized(this){
                registry.installLocaly();
                list.installLocally();
            }
            for(PhysicalNode p : registry.getAll())
                if(p != null)
                    p.installLocally();

            DebugCheckAllThere();
        }
    }

    public ArrayList<DiffusionAddress> getAllDiffusionAdresses(){
        ArrayList<DiffusionAddress> adresses = new ArrayList<DiffusionAddress>();
        this.getDiffusionNode().getAllAddresses(adresses);
        return adresses;
    }

    @Override
    public AbstractDiffusionNode getDiffusionNode(){
        return DiffusionNodeManager.getInstance().getDiffusionNode(diffusion_node_address);
    }

    @Override
    public void changeAddress(ArrayList<DiffusionAddress> adds){
        for(DiffusionAddress s : adds) diffusion_node_address.checkchanged(s);
        for(DiffusionAddress d : adds) diffusion_node_address.checkchanged(d);
    }

    @Override
    public void clearCash(){

    }

    public boolean contains(ObjectReference objectReference){
        if(!isInitialized()) return false;
        return registry.containsKey(objectReference);
    }

    @Override
    public boolean prefetch(){
        return true;
    }

    public void getAllneighbours(ArrayList<PartitionAddress> neighbouringpartitions, ArrayList<PartitionManager> tobesent){
        for(PartitionAddress p : partition_address.getNeighbours())
            if(!p.getHost().equals(partition_address.getHost()))
                neighbouringpartitions.add(p);
    }


    public void debug_checkList(){
        if(!isInitialized()) return;
        registry.debug_checkifListcontained(list);
    }


    public void debug_checkLocalityOfPhyisics(){
        if(!isInitialized()) return;
        if(!Hosts.isOnLocalHost(getAddress().getHost())) throw new RuntimeException("this should be local!");
        for(PhysicalNode n : registry.getAll())
            if(!n.getSoNode().isLocal())
                throw new RuntimeException("all of this should be local!");
    }

    public void debug_checkIfRefAtTheRightPlace(){
        Iterator iter = getIterator();
        if(!isInitialized()) return;
        iter.next();

        int counter = 0;

        while(!iter.isAtEnd()){
            ObjectReference l = iter.getCurrent();
            counter++;
            if(!partition_address.containsCoordinates(l.getPosition())){
                OutD.println(partition_address);
                OutD.print("");
                OutD.println(l);
                OutD.println(ORR.I().get(l.address));
                AbstractPartitionManager temp2 = PartitionManagerResolver.I().resolve(l.partition_id);
                if(!temp2.getAddress().containsCoordinates(l.getPosition()))
                    System.out.println("not event this contains cords222!!!");
                System.out.println("not event this contains cords!!!");
            }
            iter.next();
        }
        if(counter != list.count()) System.out.println("not the same damn!");
    }

    public static void debug_checkright(){
        for(PartitionManager pm : PartitionManagerResolver.I().getLocalPartitions())
            pm.debug_checkIfRefAtTheRightPlace();
    }

    public String toString(){
        return "pma = " + this.partition_address + "";
    }

    public boolean shallIBeProcessed(ObjectReference r){
        if(!isInitialized()) return false;
        return list.shallIBeProcessed(r);
    }

    public void setDependeciesOnHosts(){
        if(!isInitialized()) return;
        for(PhysicalNode p : registry.getAll())
            p.checkHostDependence();
    }

    public int countRemoteReferences(String mostBooredHost){
        int i = 0;
        if(!isInitialized()) return 0;
        for(PhysicalNode p : registry.getAll()) if(p.getDependingHosts().contains(mostBooredHost)) i++;
        return i;
    }

    public transient ArrayList<PartitionManager> searchpartitions;

    public void gatherImportantLocalNeighbours(){
        searchpartitions = new ArrayList<PartitionManager>();
        for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()){
            double d1[] = p.getAddress().getCenter();
            double d2[] = this.getAddress().getCenter();
            double absdist[] = Matrix.subtract(d1, d2);
            double b1[] = Matrix.subtract(p.getAddress().getCenter(), p.getAddress().getLowerRightCornerBack());
            double b2[] = Matrix.subtract(getAddress().getCenter(), getAddress().getLowerRightCornerBack());

            //are the two cuboids closer then 3x cell_radius if so discard!
            absdist[0] = Math.abs(absdist[0]) - b1[0] - b2[0] - SpaceNodeFacade.current_max_radius * 2.5;
            if(absdist[0] > 0) continue;
            absdist[1] = Math.abs(absdist[1]) - b1[1] - b2[1] - SpaceNodeFacade.current_max_radius * 2.5;
            if(absdist[1] > 0) continue;
            absdist[2] = Math.abs(absdist[2]) - b1[2] - b2[2] - SpaceNodeFacade.current_max_radius * 2.5;
            if(absdist[2] > 0) continue;
            searchpartitions.add(p);
        }
        //		ShowConsoleOutput.println("size of neighborus : "+searchpartitions.size());
    }

    private boolean isInitialized(){
        return list != null && registry != null;
    }


    public ArrayList<PartitionManager> getSerachPartitions(){
        return searchpartitions;
    }


    public void DebugCheckallNodes(){
        if(registry == null) return;
        registry.DebugCheckAllNodes_afterRemoval();
        list.DebugCheckAllNodes_afterRemoval();
        ArrayAccessHashTable nodes = MultiThreadScheduler.getNodesToProcess();
        for(int i = 0; i < nodes.size(); i++){
            PhysicalNode s = nodes.get(i);
            if(s == null) continue;
            ObjectReference ref = s.getSoNode().getObjectRef();
            if(ref.partition_id != partition_address.address) continue;
            if(!registry.containsKey(ref)) System.out.println("missing!");
            if(!list.contains(ref)) System.out.println("missing!");

        }
    }

    public void DebugCheckSameContents(ObjectReference r, String caller){
        boolean tested = false;
        int i = 0;
        while(!tested){
            i++;
            if(i > 100)
                System.out.println("PartitionManager.DebugCheckSameContents() - Number of cyclical checks: " + i);

            //System.out.println("registry: " + registry.getAllObjectReferences().size());
            //System.out.println("list: " + list.getCounter());
            if(registry.containsKey(r) != list.contains(r)){
                Boolean a = registry.containsKey(r);
                Boolean b = list.contains(r);
                System.out.println("PartitinoManager.DebugCheckSameContents() : Error! When [" + caller + "] registry has key: " + a + "\t\tlist has key: " + b);
            }
            tested = true;
        }
    }

    private void DebugCheckAllThere(){
        for(PhysicalNode p : registry.getAll()){
            if(p != null){
                ObjectReference ref = p.getSoNode().getObjectRef();
                DebugCheckSameContents(ref, "debug_all");
            }
        }
        Iterator iter = list.getIterator();
        while(!iter.isAtEnd()){
            ObjectReference p = iter.getCurrent();
            if(p != null) DebugCheckSameContents(p, "debug_all");
            iter.next();
        }
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

        // partition address
        partition_address = new PartitionAddress();
        partition_address.deserialize(is);

        // diffusion node address
        diffusion_node_address = new DiffusionAddress();
        diffusion_node_address.deserialize(is);

        init();

        // registry
        registry.deserialize(is);

        // list
        list.deserialize(is);
    }

    public void serialize(DataOutputStream os) throws IOException{

        // partition address
        partition_address.serialize(os);

        // diffusion node address
        diffusion_node_address.serialize(os);

        // registry
        registry.serialize(os);

        // list
        list.serialize(os);

    }
}


