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

import simbiotics.plugs.base.Exporter;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;
import cx3dp.utilities.RingBuffer;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;


public class ObjectReference implements Serializable, CustomSerializable {

    // object position
    private double[] position;

    // object address
    public long address;

    // object parent partition id
    public long partition_id;

    // object radius
    private double radius = 0;

    // activity history
    private static HashT<Long, RingBuffer<String>> history = new HashT<Long, RingBuffer<String>>();

    /** Constructors **/
    public ObjectReference(){}
    public ObjectReference(long address, double[] position, PartitionAddress partition_address){
        this.address = address;
        this.position = position.clone();
        this.partition_id = partition_address.address;
    }
    public ObjectReference(long address, double[] position, long partition_id){
        this.address = address;
        this.position = position.clone();
        this.partition_id = partition_id;
    }



    @Override
    public boolean equals(Object o){
        if(!(o instanceof ObjectReference)) return false;
        return (((ObjectReference)o).address == address);
    }

    public int hashCode(){
        return (new Long(address)).hashCode();
    }

    public String toString(){
        return "address= " + address + " position = (" + getPosition()[0] + "," + getPosition()[1] + "," + getPosition()[2] + ")";  //partitionID= "+getPartitionId().address+" hostid= "+getPartitionId().getHost();
    }

    public double distanceTo(ObjectReference ref){
        return Matrix.distance(getPosition(), ref.getPosition());
    }

    public void setPartitionId(PartitionAddress partition_address){
        if(partition_address != null)
            partition_id = partition_address.address;
        else{
            System.out.println("ObjectReference.setPartitionId() : Error! Partition address is null.");
            partition_id = -1;
        }
    }


    public PartitionAddress getPartitionId(){
        AbstractPartitionManager pid = PartitionManagerResolver.I().resolve(partition_id);
        if(pid == null)
            System.out.println("ObjectReference.getPartitionId() : getting pid[" + partition_id + "]\taddress["+address+"]\tposition[" + Exporter.formatDoubleArray(getPosition()) + "]");

        return pid.getAddress();

    }

    public ObjectReference getCopy(){
        ObjectReference new_obj_ref = new ObjectReference();
        new_obj_ref.address = address;
        new_obj_ref.partition_id = partition_id;
        new_obj_ref.position = position.clone();
        return new_obj_ref;
    }

    public void setRadius(double radius){
        this.radius = radius;
    }

    public double getRadius(){
        return radius;
    }

    public void setPosition(double[] position){
        this.position = position;
    }

    public double[] getPosition(){
      //  for(int i = 0; i < 3; i++)

        return position;
    }


    public RingBuffer<String> getHistory(){
        if(!history.containsKey(this.address)){
            history.put(this.address, new RingBuffer<String>(10));
        }
        return history.get(this.address);
    }

    public static HashT<Long, RingBuffer<String>> getAllHistory(){
        return history;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {
        address = is.readLong();
        double x_position = is.readDouble();
        double y_position = is.readDouble();
        double z_position = is.readDouble();
        position = new double[]{x_position, y_position, z_position};
        partition_id = 1;
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeLong(address);
        os.writeDouble(position[0]);
        os.writeDouble(position[1]);
        os.writeDouble(position[2]);
    }
}
