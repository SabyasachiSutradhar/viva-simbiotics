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

package simbiotics.library.behaviour.motility;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

import static cx3dp.utilities.Matrix.randomNoise;

/**
 * Created by jonny on 20/10/15.
 */
public class RandomWalk extends Behaviour {

    public double random_constant;
    private double sqrt_of_timestep;

    /** Random Walk Constructor(s) **/
    public RandomWalk(){
        this(1);
    }
    public RandomWalk(double random_constant){
        this.random_constant = random_constant;
        this.behaviour_type = "random_walk";
        this.sqrt_of_timestep = Math.sqrt(Constants.get("TIME_STEP"));
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        Geometry geometry =  agent.getGeometry();
        geometry.applyForce(generateRandomForce(random_constant));
    }

    public double[] generateRandomForce(double random_constant){
       return randomNoise(random_constant / sqrt_of_timestep, 3);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){
        random_constant = module_data.getDouble("random_constant");
    }

    /** Get a copy of this module **/
    @Override
    public iBehaviour getCopy() {
        RandomWalk walk = new RandomWalk(random_constant);
        walk.behaviour_id = behaviour_id;
        walk.inheritance_probability = inheritance_probability;
        return walk;
    }

    public void setRandomConstant(double random_constant){
        this.random_constant = random_constant;
    }

    public double getRandomConstant(){
        return random_constant;
    }
}
