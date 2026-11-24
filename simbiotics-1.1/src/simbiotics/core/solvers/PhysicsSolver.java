/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.core.solvers;

import simbiotics.core.engine.Library;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.orientation.Axis;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 08/07/15.
 */
public abstract class PhysicsSolver implements Serializable {
    public String id;
    public Geometry geometry;
    public ArrayList<PhysicalForce> forces;
    public int dimensions;
    public Axis axis;
    public double plane;
    private HashMap<String, Object> forcesAsMap;

    /** Constructors **/
    public PhysicsSolver(String id, PhysicalForce... forces){
        this.id = id;
        defineForces(forces);
    }
    public PhysicsSolver(String id, Geometry geometry, ArrayList<PhysicalForce> forces){
        this.id = id;
        this.geometry = geometry;
        defineForces(forces);
    }

    /** Abstract methods **/
    public abstract boolean runPhysics(Geometry geometry);
    public abstract void applyPhysicsCalculations(Geometry geometry);
    public abstract PhysicsSolver installInto(Geometry geometry);

    /** Define forces associated with the physical system **/
    public void defineForces(ArrayList<PhysicalForce> forces){
        if(this.forces == null) this.forces = new ArrayList<PhysicalForce>();
        for(PhysicalForce force: forces) defineForce(force);
    }
    public void defineForces(PhysicalForce... forces){
        if(this.forces == null) this.forces = new ArrayList<PhysicalForce>();
        for(PhysicalForce force: forces) defineForce(force);
    }
    public void defineForce(PhysicalForce force){
        forces.add(force);
        force.setPhysicalSystem(this);
    }

    /** Get a copy of the physical forces associated with this physical system (to insert into a Geometry reference) **/
    public ArrayList<PhysicalForce> copyForces(){
        ArrayList<PhysicalForce> forces = new ArrayList<PhysicalForce>();
        for(PhysicalForce force: this.forces) forces.add(force.getCopy());
        return forces;
    }

    /** Getters and setters **/
    public void setGeometry(Geometry geometry){
        this.geometry = geometry;
    }
    public Geometry getGeometry(){
        return geometry;
    }
    public ArrayList<PhysicalForce> getForces() {
        return forces;
    }

    public int getNumberOfDimensions(){
        return dimensions;
    }

    public boolean is2D(){
        return dimensions == 2;
    }
    public double getPlane(){
        return plane;
    }
    public Axis getAxis(){
        return axis;
    }

    public String getID(){
        return id;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////
    public void deserialize(DataInputStream is) throws IOException {
        id = is.readUTF();
        int num_of_forces = is.readInt();
        for(int i = 0; i < num_of_forces; i++){
            String force_id = is.readUTF();
            PhysicalForce force = Library.getForce(force_id);
            force.deserialize(is);
            forces.add(force);
        }
    }

    public void serialize(DataOutputStream os) throws IOException {
        os.writeUTF(id);
        os.writeInt(forces.size());
        for(PhysicalForce force : forces){
            os.writeUTF(force.getID());
            force.serialize(os);
        }

    }

    public HashMap<String, PhysicalForce> getForcesAsMap(){
        HashMap<String, PhysicalForce> forces_map = new HashMap<>();
        for(PhysicalForce a_force : getForces())
        forces_map.put(a_force.getID(), a_force);
        return forces_map;
    }
}
