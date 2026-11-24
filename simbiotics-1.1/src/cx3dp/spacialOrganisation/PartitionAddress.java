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

import cx3dp.utilities.Cuboid;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;

public class PartitionAddress extends Cuboid implements Serializable {

    private String host;
    public long address;

    public PartitionAddress(){}
    public PartitionAddress(String host, long parent_address, int child_id, double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        String _parent_address = Long.toString(parent_address, 8);
        this.address = Long.parseLong(_parent_address + "" + child_id, 8);
        this.host = host;
    }

    public PartitionAddress(String host, double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        this.address = 1;
        this.host = host;
    }

    public PartitionAddress(String host, long address, double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        this.address = address;
        this.host = host;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Neighbours         			////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Gets all neighbouring partitions (cuboids) **/
    public ArrayList<PartitionAddress> getNeighbours(){
        ArrayList<PartitionAddress> neighbour_addresses = new ArrayList<PartitionAddress>();

        for(PartitionAddress address : PartitionManagerResolver.I().getAllPartitionAddresses())
            if(areWeNeighbours(address))
                neighbour_addresses.add(address);

        return neighbour_addresses;
    }



    public String toString(){
        return "address= " + getOctId() + "" +
                "host " + host +
                " uppercorner= (" + getUpperLeftCornerFront()[0] + "," + getUpperLeftCornerFront()[1] + "," + getUpperLeftCornerFront()[2] + ")\n" +
                " lowercorner= (" + getLowerRightCornerBack()[0] + "," + getLowerRightCornerBack()[1] + "," + getLowerRightCornerBack()[2] + ") " +
                " partitionID= " + address + " hostid= " + getHost();
    }

    public PartitionAddress getCopy(){
        return new PartitionAddress(host, address, getUpperLeftCornerFront().clone(), getLowerRightCornerBack().clone());
    }


    public void setHost(String host){
        this.host = host;
    }

    public String getHost(){
        return host;
    }

    @Override
    public boolean equals(Object o){
        if(!(o instanceof PartitionAddress)) return false;
        return address == ((PartitionAddress)o).address;
    }

    public int hashCode(){
        return new Long(address).hashCode();
    }




    public String getOctId(){

        return Long.toString(this.address, 8);
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {
        super.deserialize(is);
        host = is.readUTF();
        address = is.readLong();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeUTF(host);
        os.writeLong(address);
    }

}
