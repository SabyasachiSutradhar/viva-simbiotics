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
import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 11/07/15.
 */
public class Friction extends PhysicalForce {
    public double friction_constant = 1.0;

    /** Constructors **/
    public Friction(){
        super("friction");
    }
    public Friction(double friction_constant){
        super("friction");
        this.friction_constant = friction_constant;
    }
    public Friction(String id){
        super(id);
    }

    /** Get the force of friction **/
    public double[] getForce(Geometry geometry){
        return Matrix.scalarMult(-friction_constant, geometry.mass_velocity);
    }

    /** Get a copy of this friction component **/
    public Friction getCopy(){
        return new Friction(friction_constant);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject force_data){
        friction_constant = force_data.getInt("friction_constant");
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        friction_constant = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeDouble(friction_constant);
    }

    public void parseJSON(Object data){
        friction_constant = (double)data;
    }

    public Object getData(){
        return friction_constant;
    }
}
