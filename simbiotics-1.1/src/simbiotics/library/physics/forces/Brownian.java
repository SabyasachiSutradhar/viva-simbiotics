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
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.randomNoise;

/**
 * Created by jonny on 11/07/15.
 */
public class Brownian extends PhysicalForce {
    public double brownian_constant = 1.0;
    protected double square_root_of_timestep;

    /** Constructors **/
    public Brownian(){
        super("brownian");
    }
    public Brownian(double brownian_constant){
        this();
        this.brownian_constant = brownian_constant;
        this.square_root_of_timestep = Math.sqrt(Constants.get("TIME_STEP"));
    }
    public Brownian(String id){
        super(id);
    }

    /** Get the force of brownian motion (random force) **/
    public double[] getForce(Geometry geometry){
        return randomNoise(brownian_constant / square_root_of_timestep, 3);
    }

    /** Get a copy of this brownian motion component **/
    public Brownian getCopy(){
        return new Brownian(brownian_constant);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject constant_data){
        brownian_constant = constant_data.getDouble("brownian_constant");
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        brownian_constant = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeDouble(brownian_constant);
    }

    public void parseJSON(Object data){
        brownian_constant = (double)data;
        System.out.println("BROWN: " + brownian_constant);
    }

    public Object getData(){
        return brownian_constant;
    }
}
