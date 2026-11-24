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
public class PaperDisplacement extends PhysicalForce {
    protected double square_root_of_timestep;
    protected double time_step;
    public double rate = 100;
    public double boltzmann = 138e-5; //1.38064852 × 10-23 m2 kg s-2 K-1
    public double temperature = 40;
    public double viscosity = 0.0000001;
    public double range_factor = 4.5;

    /** Constructors **/
    public PaperDisplacement(){
        this(0);
    }
    public PaperDisplacement(double brownian_constant){
        super("paper_displacement");
        this.time_step = Constants.get("TIME_STEP");
        this.square_root_of_timestep = Math.sqrt(time_step);
    }
    public PaperDisplacement(String id){
        super(id);
    }
    public PaperDisplacement getCopy(){
        PaperDisplacement displacement = new PaperDisplacement();
        displacement.boltzmann = boltzmann;
        displacement.temperature = temperature;
        displacement.viscosity = viscosity;
        displacement.range_factor = range_factor;
        displacement.rate = rate;
        return displacement;
    }


    /** Get the force of brownian motion (random force) **/
    public double[] getForce(Geometry geometry){
        if(Math.random() > (rate * time_step))
            return new double[]{0.0, 0.0, 0.0};

        double radius = geometry.getRadius();
        double rod_length = radius * 2;
        double rod_cap_lengths = 2 * radius;
        double rod_total_length = rod_length + rod_cap_lengths;

        double num_of_neighbours_within_10r = geometry.getNeighboringPhysicalNodes(range_factor * radius).size();
        double viscosity_coefficient = viscosity / ((Math.pow(2, num_of_neighbours_within_10r) * 0.01) + 0.99);
        viscosity_coefficient = viscosity + (viscosity - viscosity_coefficient);

        double fxy = 3 * Math.PI * viscosity_coefficient * rod_total_length / Math.log(rod_total_length / radius);
        double target_msd = Math.sqrt(2 * time_step * boltzmann * temperature / fxy);
        return randomNoise(target_msd, 3);
    }
    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject constant_data){

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }
}
