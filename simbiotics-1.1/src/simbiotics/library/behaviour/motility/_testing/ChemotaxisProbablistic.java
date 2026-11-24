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

package simbiotics.library.behaviour.motility._testing;

import cx3dp.utilities.Matrix;
import simbiotics.library.behaviour.motility.ChemotaxisFunction;
import simbiotics.library.behaviour.motility.MotionState;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

/**
 * Created by jonny on 20/10/15.
 */
public class ChemotaxisProbablistic extends Behaviour {
    public MotionState motion_state;

    public double[] memory; // molecules/(micron)^3
    public String chemo_attractant;
    public double last_update;
    public double time_step;
    public double memory_duration = 3; // USUALLLY 5

    public double run_force = 22; // USUALLY 10
    public double rate = 80;

    public double half_sat = 0.0000005;

    public boolean interpolated = true;

    public double p_tumble_if_ascending = 8; // USUALLY 10
    public double p_tumble_if_descending = 60; // USUALLY 85
    public double p_tumble_pivot = p_tumble_if_ascending + (Math.abs(p_tumble_if_descending - p_tumble_if_ascending) / 2);

    public ChemotaxisFunction function = ChemotaxisFunction.NORMAL;

    /** Conjugation Constructor(s) **/
    public ChemotaxisProbablistic(){
        this.behaviour_type = "chemotaxis";
        this.motion_state = MotionState.TUMBLING;
        this.memory = new double[2];
        this.time_step = Constants.get("TIME_STEP");
        this.last_update = World.getInstance().getWorldTime();
    }
    public ChemotaxisProbablistic(String chemoattracant){
        this.behaviour_type = "chemotaxis";
        this.motion_state = MotionState.TUMBLING;
        this.memory = new double[2];
        this.time_step = Constants.get("TIME_STEP");
        this.last_update = World.getInstance().getWorldTime();
        this.chemo_attractant = chemoattracant;
    }
    public ChemotaxisProbablistic(String chemo_attractant, double p_tumble_if_ascending, double p_tumble_if_descending, double p_tumble_pivot){
        this.behaviour_type = "chemotaxis";
        this.motion_state = MotionState.TUMBLING;
        this.p_tumble_if_ascending = p_tumble_if_ascending;
        this.p_tumble_if_descending = p_tumble_if_descending;
        this.p_tumble_pivot = p_tumble_pivot;
        this.memory = new double[2];
        this.time_step = Constants.get("TIME_STEP");
        this.last_update = World.getInstance().getWorldTime();
        this.chemo_attractant = chemo_attractant;
    }
    public iBehaviour getCopy() {
        ChemotaxisProbablistic chemotaxis = new ChemotaxisProbablistic();
        chemotaxis.p_tumble_if_ascending = p_tumble_if_ascending;
        chemotaxis.p_tumble_if_descending = p_tumble_if_descending;
        chemotaxis.p_tumble_pivot = p_tumble_pivot;
        chemotaxis.memory_duration = memory_duration;
        chemotaxis.chemo_attractant = chemo_attractant;
        chemotaxis.interpolated = interpolated;
        chemotaxis.run_force = run_force;
        chemotaxis.function = function;
        chemotaxis.rate = rate;
        chemotaxis.half_sat = half_sat;
        return chemotaxis;
    }

    public void apply(){

    }


    int n = 0;
    /** Run the module at each iteration **/
    @Override
    public void run(){
        double conc = agent.getBody().getExtracellularConcentration(chemo_attractant);
        double current_rate = rate * (conc / (half_sat + conc));

        if(Math.random() > (current_rate * time_step))
            return;


        if(n++ % (memory_duration / time_step) == 0)
            rememberConcentrations();


        if(World.getRandomDouble() < (function.equals(ChemotaxisFunction.SIGMOIDAL) ? pTumblingSigmoidal() : pTumbling()) * time_step)
            tumbleMotion();
        else
            runMotion();
    }

    public void rememberConcentrations(){
        memory[1] = memory[0];
        memory[0] = interpolated ? agent.getBody().getSheppardConcentration(chemo_attractant) : agent.getBody().getExtracellularConcentration(chemo_attractant);
        n = 0;
    }

    public void tumbleMotion(){
        agent.getBody().setDirection(Maths.randomUnitVector());
    }

    public void runMotion(){
        Geometry geometry = agent.getGeometry();
        geometry.applyForce(Matrix.scalarMult(run_force, geometry.getDirection()));
    }

    public double pTumblingSigmoidal(){

        double slope_intensity = 20000;

        double difference = memory[0] - memory[1];
        return 100 - (100 / (1 + Math.exp(-slope_intensity * difference)));
    }

    public double pTumbling(){

        // calculate the gradient ratio ( >1 = ascending gradient, <1 = descending gradient
        double gradient_ratio = memory[0] / memory[1];

        // is descending gradient, high change of a tumble
        if(1 > gradient_ratio)
            return p_tumble_if_descending;

        // though ascending, there's a probablity of a tumble which is inversely proportional to the gradient ratio (the more positive the gradient, the less chance of tubmle)
        double p_proportional_tumble = p_tumble_pivot * time_step;
        if(p_proportional_tumble / gradient_ratio > World.getRandomDouble())
            return p_proportional_tumble / gradient_ratio;

        // if ascending gradient then small chance of tumble
        return p_tumble_if_ascending;
    }


    public void addSubstanceAttractant(String substance_id){
        this.chemo_attractant = substance_id;
    }
    public void setRunForce(double run_force){
        this.run_force = run_force;
    }
    public void setChemotaxisFunction(ChemotaxisFunction function){
        this.function = function;
    }
}
