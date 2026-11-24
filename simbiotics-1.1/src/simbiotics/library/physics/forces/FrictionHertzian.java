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

import cx3dp.utilities.Matrix;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 11/07/15.
 */
public class FrictionHertzian extends PhysicalForce {
    protected double friction_constant;

    /** Constructors **/
    public FrictionHertzian(){
        super("friction");
        this.friction_constant = 0;
    }
    public FrictionHertzian(double friction_constant){
        super("friction");
        this.friction_constant = friction_constant;
    }
    public FrictionHertzian(String id){
        super(id);
    }

    /** Get the force of friction **/
    public double[] getForce(Geometry geometry){
        if(geometry.collidedWithBoundary()){
            BoundaryData boundary_data = geometry.getBoundaryData();
            double depth = (double)boundary_data.getProperty("depth");
            double a_value = Math.sqrt(geometry.getRadius() * depth);

            System.out.println("a: " + a_value);

        }
        return Matrix.scalarMult(-friction_constant, geometry.mass_velocity);
    }

    /** Get a copy of this friction component **/
    public FrictionHertzian getCopy(){
        return new FrictionHertzian(friction_constant);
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
}
