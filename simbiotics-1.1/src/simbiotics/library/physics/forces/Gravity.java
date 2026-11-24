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

package simbiotics.library.physics.forces;

import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 11/07/15.
 */
public class Gravity extends PhysicalForce {
    public double gravity_constant = 0.1;

    /** Constructors **/
    public Gravity(){
        super("gravity");
    }
    public Gravity(double gravityConstant){
        super("gravity");
        this.gravity_constant = gravityConstant;
    }
    public Gravity(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        return new double[]{0, -geometry.mass * gravity_constant, 0};
    }

    /** Get a copy of this gravity component **/
    public Gravity getCopy(){
        return new Gravity(gravity_constant);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject force_data){
        gravity_constant = force_data.getDouble("gravity_constant");
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        gravity_constant = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeDouble(gravity_constant);
    }

    public void parseJSON(Object data){
        gravity_constant = (double)data;
    }

    public Object getData(){
        return gravity_constant;
    }
}
