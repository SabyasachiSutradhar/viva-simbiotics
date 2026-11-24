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

package cx3dp.physics.diffusion;

import cx3dp.parallelization.communication.Hosts;
import cx3dp.utilities.Cuboid;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;

public class DiffusionAddress extends Cuboid implements Serializable {

    public DiffusionAddress(String host, long parent_id, int child_id, double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        String temps = Long.toString(parent_id, 8);
        this.id = Long.parseLong(temps + "" + child_id, 8);
        this.host = host;
    }

    public DiffusionAddress(){

    }

    public DiffusionAddress(DiffusionAddress orig){
        super(orig.getUpperLeftCornerFront(), orig.getLowerRightCornerBack());
        this.id = orig.id;
        this.setHost(orig.host);
    }

    public DiffusionAddress(String localHost, double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        this.id = 1;
        this.host = localHost;
    }

    private static final long serialVersionUID = 4483303145133853458L;
    public long id;
    private String host;

    public boolean isLocal(){
        return Hosts.isOnLocalHost(host);
    }

    public boolean containedLocal(){
        return DiffusionNodeManager.getInstance().containsLocally(this);
    }

    @Override
    public boolean equals(Object o){
        if(!(o instanceof DiffusionAddress))
            return false;
        return (((DiffusionAddress)o).id == id);
    }

    public int hashCode(){
        return (new Long(id)).hashCode();
    }

    public void setHost(String host){
        this.host = host;
    }

    public String getHost(){
        return host;
    }

    public void checkchanged(DiffusionAddress changed){
        if(changed.id == id)
            host = changed.host;
    }

    public String toString(){
        return this.id + ": " + Long.toString(this.id, 8) + "" + " " + this.host;
    }


    public String getOctId(){

        return Long.toString(this.id, 8);
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        id = is.readLong();
        host = is.readUTF();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        super.serialize(os);
        os.writeLong(id);
        os.writeUTF(host);
    }

}
