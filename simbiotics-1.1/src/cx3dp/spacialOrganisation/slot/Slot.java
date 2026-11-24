/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.spacialOrganisation.slot;

import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.iSpatialRepresentation;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.Param;
import cx3dp.gui.simulation.OutD;
import cx3dp.gui.spacialOrganisation.DrawSlotGrid;
import simbiotics.core.scheduler.MultiThreadScheduler;
import cx3dp.spacialOrganisation.IObjectReferenceSearchVisitor;
import cx3dp.spacialOrganisation.iToExecute;
import cx3dp.spacialOrganisation.Iterator;
import cx3dp.spacialOrganisation.ORR;
import cx3dp.spacialOrganisation.OptimisticExecuter;
import cx3dp.utilities.ArrayAccessHashTable;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;
import simbiotics.utils.tools.deserialisation.Installer;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;


public class Slot extends Cuboid implements Serializable, iSpatialRepresentation {

    private transient HashT<Integer, Lock> locks;
    public double[] unit = new double[3];
    public double[] unit2;
    private static double max_radius_seen;
    private AtomicInteger counter = new AtomicInteger();
    //HashT<Long,ObjectReference> totalList = old HashT<Long,ObjectReference>();

    public DirtyLinkedList<ObjectReference>[][][] slots;
    public int[] res = new int[3];

    /** Slot constructor - initialise the cuboid and subslots (with a given upper and lower corner, as a resolution for subslot partitioning) **/
    public Slot(double[] corner1, double[] corner2, int resolution){
        super(corner1, corner2);

        double[] dist = Matrix.subtract(corner1, corner2);

        // initialise the resolutions
        for(int i = 0; i < 3; i++){
            res[i] = (int) Math.min(dist[i] / (max_radius_seen * 1.5), resolution);
            if(res[i] == 0)
                res[i] = 1;
        }

        // initialise the slots
        slots = new DirtyLinkedList[res[0]][res[1]][res[2]];

        // get the max and min (the reason these are resolved via a function call is due to the fact that corner1 and corner2 could be in different orders (min, max) or (max, min))
        double[] max = getUpperLeftCornerFront();
        double[] min = getLowerRightCornerBack();
        for(int i = 0; i < 3; i++)
            unit[i] = (max[i] - min[i]) / res[i];
        unit2 = Matrix.scalarMult(0.5, unit);
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	        Search        			////////////////////
    ////////////////////////////////////////////////////////////////////////

    public DirtyLinkedList<ObjectReference> getSlotContent(int[] indices){
        return slots[indices[0]][indices[1]][indices[2]];
    }

    private boolean visitworth(int[] indices){
        if(slots[indices[0]][indices[1]][indices[2]] == null)
            return false;
        if(!dirtyRegion(indices))
            return false;
        return true;
    }

    private boolean distanceInRange(double[] geometry_position, int[] search_position, double radius){
        double[] lrc = getLowerRightCornerBack();

        double c0 = lrc[0] + search_position[0] * unit[0] + unit2[0];
        double c1 = lrc[1] + search_position[1] * unit[1] + unit2[1];
        double c2 = lrc[2] + search_position[2] * unit[2] + unit2[2];

        double[] center = new double[3];
        center[0] = c0;
        center[1] = c1;
        center[2] = c2;

        double[] distance = World.getInstance().getShortestVectorBetween(geometry_position, center);
        distance[0] = Math.max(distance[0] - unit2[0], 0);
        distance[1] = Math.max(distance[1] - unit2[1], 0);
        distance[2] = Math.max(distance[2] - unit2[2], 0);
        if(distance[0] > radius)
            return false;
        if(distance[1] > radius)
            return false;
        if(distance[2] > radius)
            return false;
        return distance[0] * distance[0] + distance[1] * distance[1] + distance[2] * distance[2] < radius * radius;
    }

    public int[] coordinatesToIndices(double[] pos){
        final double[] max = getUpperLeftCornerFront();
        final double[] min = getLowerRightCornerBack();
        int[] index = new int[3];
        index[0] = Math.min(Math.max(0, (int) (res[0] / (max[0] - min[0]) * (pos[0] - min[0]))), res[0] - 1);
        index[1] = Math.min(Math.max(0, (int)(res[1] / (max[1] - min[1]) * (pos[1] - min[1]))), res[1] - 1);
        index[2] = Math.min(Math.max(0, (int)(res[2] / (max[2] - min[2]) * (pos[2] - min[2]))), res[2] - 1);
        return index;
    }

    public int[] coordinatesToIndicesUnbound(double[] pos){
        final double[] max = getUpperLeftCornerFront();
        final double[] min = getLowerRightCornerBack();
        int[] index = new int[3];
        index[0] = (int)(res[0] / (max[0] - min[0]) * (pos[0] - min[0]));
        index[1] = (int)(res[1] / (max[1] - min[1]) * (pos[1] - min[1]));
        index[2] = (int)(res[2] / (max[2] - min[2]) * (pos[2] - min[2]));
        return index;
    }



    public int[] coordinatesToIndicesWithWrap(double[] pos){
        int[] index = new int[3];

        World.getInstance().wrapVectorByWorldBounds(pos);

        double[] max = getUpperLeftCornerFront();
        double[] min = getLowerRightCornerBack();

        index[0] = Math.min(Math.max(0, (int) (res[0] / (max[0] - min[0]) * (pos[0] - min[0]))), res[0] - 1);
        index[1] = Math.min(Math.max(0, (int) (res[1] / (max[1] - min[1]) * (pos[1] - min[1]))), res[1] - 1);
        index[2] = Math.min(Math.max(0, (int) (res[2] / (max[2] - min[2]) * (pos[2] - min[2]))), res[2] - 1);

        return index;
    }

    public ArrayList<DirtyLinkedList<ObjectReference>> getSlots(double[] position, double radius){
        ArrayList<DirtyLinkedList<ObjectReference>> slots = new ArrayList<>();

        double[] start_position = Matrix.add(position, new double[]{-radius, -radius, -radius});
        double[] end_position = Matrix.add(position, new double[]{radius, radius, radius});

        double d_x = getSideLengths()[0] / getRes()[0];
        double d_y = getSideLengths()[1] / getRes()[1];
        double d_z = getSideLengths()[2] / getRes()[2];

        double[] current_position = new double[3];
        for(double x = start_position[0]; x < end_position[0]; x += d_x){
            for(double y = start_position[1]; y < end_position[1]; y += d_y){
                for(double z = start_position[2]; z < end_position[2]; z += d_z){
                    current_position[0] = x;
                    current_position[1] = y;
                    current_position[2] = z;

                    int[] indices = coordinatesToIndicesWithWrap(current_position);
                    slots.add(getSlotContent(indices));
                }
            }
        }
        return slots;
    }

    public int[] wrapIndices(int[] indices){
        final int max_x = res[0];
        while(indices[0] < 0)
            indices[0] += max_x;
        while(indices[0] >= max_x)
            indices[0] %= max_x;

        final int max_y = res[1];
        while(indices[1] < 0)
            indices[1] += max_y;
        while(indices[1] >= max_y)
            indices[1] %= max_y;

        final int max_z = res[2];
        while(indices[2] < 0)
            indices[2] += max_z;
        while(indices[2] >= max_z)
            indices[2] %= max_z;

        return indices;
    }

    public void searchRange(ObjectReference geometry_ref, double radius, boolean force_radius, IObjectReferenceSearchVisitor visitor){
        final double[] geometry_position = geometry_ref.getPosition();
        max_radius_seen = Math.max(radius, max_radius_seen);

        double[] start_position = Matrix.subtractScalar(geometry_position, radius);
        double[] end_position = Matrix.addScalar(geometry_position, radius);

        if(World.getInstance().getPhysicsSolver().is2D()){
            start_position[World.getInstance().getPhysicsSolver().getAxis().ordinal()] = World.getInstance().getPhysicsSolver().getPlane();
            end_position[World.getInstance().getPhysicsSolver().getAxis().ordinal()] = World.getInstance().getPhysicsSolver().getPlane();
        }

        final int[] start = coordinatesToIndicesUnbound(start_position);
        final int[] end = coordinatesToIndicesUnbound(end_position);

        final double geometry_radius = geometry_ref.getRadius();

        boolean check = false;
        for(int i = 0; i < start.length; i++){
            if(start[i] < 0 || start[i] >= res[i]){
                check = true;
                break;
            }
        }
        for(int i = 0; i < end.length; i++){
            if(end[i] < 0 || end[i] >= res[i]){
                check = true;
                break;
            }
        }

        int search_indices[] = new int[3];
        for(search_indices[0] = start[0]; search_indices[0] <= end[0]; search_indices[0]++){
            for(search_indices[1] = start[1]; search_indices[1] <= end[1]; search_indices[1]++){
                for(search_indices[2] = start[2]; search_indices[2] <= end[2]; search_indices[2]++){
                    int[] corrected_indices = search_indices.clone();

                    if(check)
                        corrected_indices = wrapIndices(corrected_indices);

                    final DirtyLinkedList<ObjectReference> neighbours = getSlotContent(corrected_indices);

                    if(neighbours == null)
                        continue;

                    ObjectReference neighbour_ref = null;

                    for(int j = 0; j < neighbours.size(); j++){
                        try{
                            neighbour_ref = neighbours.unlockedGet(j);
                        }catch(Exception e){
                            System.out.println("Slot.searchRange() : Error! One of the neighbouring nodes could not be retrieved - continuing simulation however this may cause anomalies");
                        }

                        if(neighbour_ref == null)
                            continue;

                        if(neighbour_ref.address == geometry_ref.address)
                            continue;

                        double[] neighbour_position = neighbour_ref.getPosition();
                        double total_radius = geometry_radius + neighbour_ref.getRadius() + 2; //2 as margin for having neighours with no effect

                        if(force_radius)
                            total_radius = radius;

                        double[] distance = World.getInstance().getShortestVectorBetween(geometry_position, neighbour_position);
                        final double x_distance = distance[0];
                        final double y_distance = distance[1];
                        final double z_distance = distance[2];

                        if(x_distance * x_distance + y_distance * y_distance + z_distance * z_distance > total_radius * total_radius)
                            continue;

                        visitor.visit(ORR.I().get(neighbour_ref.address));
                    }
                }
            }
        }
    }


    public void searchRange(double[] point, double radius, DrawSlotGrid s){
        int[] center = coordinatesToIndices(point);
        int[] start = coordinatesToIndices(Matrix.subtractScalar(point, radius));
        int[] end = coordinatesToIndices(Matrix.addScalar(point, radius));
        int i[] = new int[3];

        //		ShowConsoleOutput.println((start[0]-end[0])*(start[1]-end[1])*(start[2]-end[2]) +" search size"+cell_radius+" "+unitx);
        for(i[0] = start[0]; i[0] <= end[0]; i[0]++){
            for(i[1] = start[1]; i[1] <= end[1]; i[1]++){
                for(i[2] = start[2]; i[2] <= end[2]; i[2]++){
                    //	if(!indexValid(i)) continue;
                    //					if(visitworth(i))
                    //					{
                    //						if(getSlotContent(i) ==null) continue;
                    if(distanceInRange(point, i, radius))
                        s.drawColoredSlot(this, i[0], i[1], i[2]);

                    //				}
                }
            }
        }

    }


    public int[] coordinatesToIndices2(double[] pos){
        int[] index = new int[3];
        double[] max = getUpperLeftCornerFront();
        double[] min = getLowerRightCornerBack();
        index[0] = (int) (res[0] / (max[0] - min[0]) * (pos[0] - min[0]));
        index[1] = (int) (res[1] / (max[1] - min[1]) * (pos[1] - min[1]));
        index[2] = (int) (res[2] / (max[2] - min[2]) * (pos[2] - min[2]));

        return index;
    }

    public boolean indexValid(int[] index){
        if(!(index[0] >= 0 && index[0] < res[0]))
            return false;
        if(!(index[1] >= 0 && index[1] < res[1]))
            return false;
        if(!(index[2] >= 0 && index[2] < res[2]))
            return false;
        return true;
    }

    public DirtyLinkedList<ObjectReference> getSlotContent(int x, int y, int z){
        return slots[x][y][z];
    }


    public boolean doesSlotContain(int[] i){
        if(slots[i[0]][i[1]][i[2]] == null) return false;
        return true;
    }


    private Lock lock(int[] index){
        Lock t;

        if(locks == null) locks = new HashT<Integer, Lock>();
        int key = res[1] * res[0] * index[2] + res[0] * index[1] + index[0];
        while((t = locks.get(key)) == null){
            synchronized(this){
                if(!locks.containsKey(key))
                    locks.put(key, new ReentrantLock());
            }
        }
        if(t == null){
            locks.writeLock();
            t = locks.get(key);
            locks.writeUnlock();
        }
        t.lock();
        return t;
    }

    private void unlock(int[] index){
        int key = res[1] * res[0] * index[2] + res[0] * index[1] + index[0];
        Lock temp = locks.get(key);
        if(temp == null){
            locks.writeLock();
            temp = locks.get(key);
            locks.writeUnlock();
        }
        temp.unlock();
    }


    public void insert(final ObjectReference obj_ref){
        OptimisticExecuter.execute(new iToExecute() {

            public void execute(){
                int[] indices = coordinatesToIndices(obj_ref.getPosition());
                boolean is_dirty = dirtyRegion(indices);
                ORR.addHistory(obj_ref, "insert to slot" + indices[0] + ", " + indices[1] + ", " + indices[2]);
                Lock loc = lock(indices);
                if(slots[indices[0]][indices[1]][indices[2]] == null)
                    slots[indices[0]][indices[1]][indices[2]] = new DirtyLinkedList<>();

                slots[indices[0]][indices[1]][indices[2]].add(obj_ref);
                counter.incrementAndGet();
                loc.unlock();

                if(!is_dirty)
                    setRangeDirty(obj_ref, Param.MAX_DIAMETER * 2);

            }

            @Override
            public boolean check(){
                return contains(obj_ref);
            }
        });
    }

    private boolean dirtyRegion(int[] indices){
        return true;
        //		if(slots[indices[0]][indices[1]][indices[2]] == null) return false;
        //		{
        //			return slots[indices[0]][indices[1]][indices[2]].isDirty();
        //		}
    }


    public void remove(final ObjectReference r){

        OptimisticExecuter.execute(new iToExecute() {

            public void execute(){
                int[] indices = coordinatesToIndices(r.getPosition());
                ORR.addHistory(r, "remove from slot" + indices[0] + ", " + indices[1] + ", " + indices[2]);
                boolean isdirty = dirtyRegion(indices);
                Lock loc = lock(indices);
                if(slots[indices[0]][indices[1]][indices[2]] == null){
                    System.out.println("Slot.remove() : Error! Slot is null");
                    System.err.println("Slot.remove() : Error! Slot is null");
                    OutD.println("Slot.remove()");
                    OutD.println("not found:-(");
                }else{
                    if(slots[indices[0]][indices[1]][indices[2]].remove(r)){
                        counter.decrementAndGet();
                        if(counter.get() < 0){
                            System.out.println("Slot.remove(obj_ref) : Error! Counter is less than 0 (issue with storing of objects)");
                            System.err.println("Slot.remove(obj_ref) : Error! Counter is less than 0 (issue with storing of objects)");
                        }
                    }
                }
                loc.unlock();
                if(!isdirty)
                    setRangeDirty(r, Param.MAX_DIAMETER * 2);

            }

            public boolean check(){
                return !contains(r);
            }
        });
    }

    public boolean contains(ObjectReference r){
        boolean found = false;
        int[] indices = coordinatesToIndices(r.getPosition());

        //boolean  isdirty = dirtyRegion(indices);

        Lock loc = lock(indices);
        if(slots[indices[0]][indices[1]][indices[2]] == null){
            found = false;
        }else{
            boolean suc = false;
            while(!suc){
                found = slots[indices[0]][indices[1]][indices[2]].contains(r);
                suc = true;
            }
            //			if(t==false)
            //			{
            //				DirtyLinkedList<ObjectReference> temp = slots[indices[0]][indices[1]][indices[2]];
            //				int[] lp = findit(r);
            //				System.out.println("hmmm");
            //			}
        }
        loc.unlock();
        return found;
    }


    public double[] getSlotCenter(int[] p){
        return Matrix.add(getLowerRightCornerBack(), new double[]{p[0] * unit[0] + unit2[0], p[1] * unit[1] + unit2[1], p[2] * unit[2] + unit2[2]});
    }

    public Cuboid getSlotCuboid(int[] p){
        double[] lower = Matrix.add(getLowerRightCornerBack(), new double[]{p[0] * unit[0], p[1] * unit[1], p[2] * unit[2]});
        double[] upper = Matrix.add(getLowerRightCornerBack(), new double[]{p[0] * unit[0] + unit[0], p[1] * unit[1] + unit[1], p[2] * unit[2] + unit[2]});
        return new Cuboid(lower, upper);
    }

    @Override
    public int count(){
        return counter.get();
    }


    @Override
    public void debug_print(){
        int i[] = new int[3];
        for(i[0] = 0; i[0] < res[0]; i[0]++)
            for(i[1] = 0; i[1] < res[1]; i[1]++)
                for(i[2] = 0; i[2] < res[2]; i[2]++)
                    if(doesSlotContain(i))
                        OutD.println(getSlotContent(i).size());
    }


    private void setRangeDirty(ObjectReference point, double radius){
        int[] center = coordinatesToIndices(point.getPosition());
        int[] start = coordinatesToIndices(Matrix.subtract(point.getPosition(), new double[]{radius, radius, radius}));
        int[] end = coordinatesToIndices(Matrix.add(point.getPosition(), new double[]{radius, radius, radius}));
        int i[] = new int[3];

        //		ShowConsoleOutput.println((start[0]-end[0])*(start[1]-end[1])*(start[2]-end[2]) +" search size"+cell_radius+" "+unitx);
        for(i[0] = start[0]; i[0] < end[0]; i[0]++){
            for(i[1] = start[1]; i[1] < end[1]; i[1]++){
                for(i[2] = start[2]; i[2] < end[2]; i[2]++){
                    if(slots[i[0]][i[1]][i[2]] != null){
                        if(distanceInRange(point.getPosition(), i, radius)){
                            slots[i[0]][i[1]][i[2]].setDirty();
                        }
                    }
                }
            }
        }

    }

    @Override
    public void insertNode(ObjectReference closePoint, ObjectReference obj_ref){
        insert(obj_ref);
    }


    @Override
    public ObjectReference move(final ObjectReference ref, final double[] position){
        OptimisticExecuter.execute(new iToExecute() {

            public void execute(){
                int[] i1 = coordinatesToIndices(ref.getPosition());
                if(slots[i1[0]][i1[1]][i1[2]] == null){
                    int[] k = findit(ref);
                    OutD.print("so what getInstance find is: " + k[0] + ", " + k[1] + "," + k[2]);
                    OutD.println(" origrefpos: " + ref.getPosition()[0] + ", " + ref.getPosition()[1] + "," + ref.getPosition()[2]);
                }

                int[] i2 = coordinatesToIndices(position);
                remove(ref);
                ORR.addHistory(ref, "move to another  slot from " + i1[0] + ", " + i1[1] + ", " + i1[2] + " to " + i2[0] + ", " + i2[1] + ", " + i2[2]);
                ref.setPosition(position);
                insert(ref);
            }

            @Override
            public boolean check(){
                return contains(ref);
            }

        });
        return ref;
    }

    private int[] findit(ObjectReference ref){
        for(int x = 0; x < res[0]; x++){
            for(int y = 0; y < res[1]; y++){
                for(int z = 0; z < res[2]; z++){
                    DirtyLinkedList<ObjectReference> l = this.slots[x][y][z];
                    if(l == null) continue;
                    for(ObjectReference r : l){
                        if(r.address == ref.address){
                            OutD.println(" foundrefpos: " + r.getPosition()[0] + ", " + r.getPosition()[1] + "," + r.getPosition()[2]);
                            return new int[]{x, y, z};
                        }

                    }
                }
            }
        }
        return new int[]{-1, -1, -1};
    }


    private boolean equalIndices(int[] i1, int[] i2){
        if(i1[0] == i2[0] && i1[1] == i2[1] && i1[2] == i2[2])
            return true;
        return false;
    }

    /** Get an iterator for the slot **/
    @Override
    public Iterator getIterator(){
        return new cx3dp.spacialOrganisation.slot.Iterator(this);
    }

    /** Get the slot resolution **/
    public int[] getRes(){
        return res;
    }


    @Override
    public void installLocally(){
        int i[] = new int[3];
        for(i[0] = 0; i[0] < res[0]; i[0]++){
            for(i[1] = 0; i[1] < res[1]; i[1]++){
                for(i[2] = 0; i[2] < res[2]; i[2]++){
                    DirtyLinkedList<ObjectReference> l = this.slots[i[0]][i[1]][i[2]];
                    if(l == null)
                        continue;
                    for(ObjectReference r : l){
                        OutD.println("install localy Slot " + r.address);
                        ORR.I().put(r);
                    }
                }
            }
        }

    }

    private void init(){
        //slots = old DirtyLinkedList[res[0]][res[1]][res[2]];
        //OutD.println("got it all!");
    }


    @Override
    public boolean shallIBeProcessed(ObjectReference r){
        int i[] = coordinatesToIndices(r.getPosition());
        return dirtyRegion(i);
    }


    @Override
    public void DebugCheckAllNodes_afterRemoval(){
        ArrayAccessHashTable nodes = MultiThreadScheduler.getNodesToProcess();
        for(int x = 0; x < res[0]; x++){
            for(int y = 0; y < res[1]; y++){
                for(int z = 0; z < res[2]; z++){

                    DirtyLinkedList<ObjectReference> l = this.slots[x][y][z];
                    if(l == null) continue;
                    for(ObjectReference r : l){
                        if(nodes.containsKey(r.address)){
                            System.out.println("Slot.DebugCheckAllNodes_afterRemoval() : error should not exist anymore!");
                            nodes.remove(r.address);
                        }
                    }
                }
            }
        }

    }

    public int getCounter(){
        return counter.get();
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);

       //11 counter = new AtomicInteger(is.readInt());
        res[0] = is.readInt();
        res[1] = is.readInt();
        res[2] = is.readInt();
        slots = new DirtyLinkedList[res[0]][res[1]][res[2]];

        unit = new double[3];
        unit[0] = is.readDouble();
        unit[1] = is.readDouble();
        unit[2] = is.readDouble();

        unit2 = new double[3];
        unit2[0] = is.readDouble();
        unit2[1] = is.readDouble();
        unit2[2] = is.readDouble();

        max_radius_seen = is.readDouble();
        counter = new AtomicInteger();
        counter.set(is.readInt());

        for(int i = 0; i < res[0]; i++){
            for(int j = 0; j < res[1]; j++){
                for(int k = 0; k < res[2]; k++){
                    int num_of_obj_refs = is.readInt();
                    slots[i][j][k] = new DirtyLinkedList<>();
                    for(int l = 0; l < num_of_obj_refs; l++){
                        long obj_ref_address = is.readLong();
                        to_install.put(obj_ref_address, slots[i][j][k]);
                    }
                }
            }
        }
        Installer.toInstall(this);
    }

    private HashMap<Long, DirtyLinkedList> to_install = new HashMap<>();

    public void install(){

        for(Map.Entry<Long, DirtyLinkedList> list : to_install.entrySet()){
            ObjectReference obj_ref = ORR.I().get(list.getKey());
            if(obj_ref == null)
                System.out.println("Slot.install() - Error! Could not find object reference to install");
            list.getValue().add(obj_ref);
        }

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);

        //os.writeInt(counter.get());
        os.writeInt(res[0]);
        os.writeInt(res[1]);
        os.writeInt(res[2]);

        os.writeDouble(unit[0]);
        os.writeDouble(unit[1]);
        os.writeDouble(unit[2]);

        os.writeDouble(unit2[0]);
        os.writeDouble(unit2[1]);
        os.writeDouble(unit2[2]);

        os.writeDouble(max_radius_seen);
        os.writeInt(counter.get());

        for(DirtyLinkedList<ObjectReference>[][] slots_1 : slots){
            for(DirtyLinkedList<ObjectReference>[] slots_2 : slots_1){
                for(DirtyLinkedList<ObjectReference> object_references: slots_2){
                    if(object_references == null){
                        os.writeInt(0);
                        continue;
                    }
                    os.writeInt(object_references.size());
                    for(ObjectReference obj_ref : object_references)
                        os.writeLong(obj_ref.address);
                }
            }
        }
    }
}
