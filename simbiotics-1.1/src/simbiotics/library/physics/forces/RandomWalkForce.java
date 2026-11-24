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

import simbiotics.utils.json.JSONObject;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.randomNoise;

/**
 * Created by jonny on 11/07/15.
 */
public class RandomWalkForce extends PhysicalForce {
    protected double brownian_constant;
    protected double time_step;
    protected double square_root_of_timestep;
    protected double rate;

    /** Constructors **/
    public RandomWalkForce(){
        this(0, 0);
    }
    public RandomWalkForce(double brownian_constant, double rate){
        super("brownian");
        this.rate = rate;
        this.brownian_constant = brownian_constant;
        this.time_step = Constants.get("TIME_STEP");
        this.square_root_of_timestep = Math.sqrt(time_step);
    }
    public RandomWalkForce(String id){
        super(id);
    }

    /** Get the force of brownian motion (random force) **/
    public double[] getForce(Geometry geometry){
        if(Math.random() > (rate * time_step))
            return new double[]{0.0, 0.0, 0.0};
        return randomNoise(brownian_constant / square_root_of_timestep, 3);
    }

    /** Get a copy of this brownian motion component **/
    public RandomWalkForce getCopy(){
        return new RandomWalkForce(brownian_constant, rate);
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
}
