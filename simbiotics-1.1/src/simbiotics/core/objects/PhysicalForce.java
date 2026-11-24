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

package simbiotics.core.objects;

import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.Geometry;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;

/**
 * Created by jonny on 10/07/15.
 */
public abstract class PhysicalForce implements Serializable, CustomSerializable {
    public String id;
    protected PhysicsSolver physical_system;
    protected Geometry geometry;
    private Object data;

    /** Constructors **/
    public PhysicalForce(String id){
        setID(id);
    }

    /** Abstract methods **/
    abstract public double[] getForce(Geometry geometry);
    abstract public PhysicalForce getCopy();

    /** Getters and setters **/
    public String getID() {
        return id;
    }
    public void setID(String id) {
        this.id = id;
    }
    public PhysicsSolver getPhysicalSystem() {
        return physical_system;
    }
    public void setPhysicalSystem(PhysicsSolver physicsSolver) {
        this.physical_system = physicsSolver;
        setGeometry(physicsSolver.getGeometry());
    }
    public Geometry getGeometry(){
        return geometry;
    }
    public void setGeometry(Geometry geometry){
        this.geometry = geometry;
    }

    /** Parse JSON data object (load from file) **/
    public abstract void parseJSONParameters(JSONObject force_data);

    @Override
    public abstract void serialize(DataOutputStream os) throws IOException;

    @Override
    public abstract void deserialize(DataInputStream is) throws IOException;

    public void parseJSON(Object data){

    }

    public Object getData(){
        return null;
    }
}
