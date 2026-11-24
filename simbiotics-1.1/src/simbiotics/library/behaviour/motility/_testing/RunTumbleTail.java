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
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.util.ArrayList;

/**
 * Created by jonny on 20/10/15.
 */
public class RunTumbleTail extends Behaviour {
    enum MotionState {
        RUNNING, TUMBLING
    }

    public MotionState motion_state;

    double p_end_run = Constants.get("P_END_RUN");
    double p_end_tumble = Constants.get("P_END_TUMBLE");
    double run_force;
    double current_run_force;
    double time_step;

    /** Conjugation Constructor(s) **/
    public RunTumbleTail(){
        this.motion_state = MotionState.TUMBLING;
        this.behaviour_type = "run_tumble";
        this.run_force = Constants.get("FLAGELLAR_FORCE_CONSTANT");
        this.time_step = Constants.get("TIME_STEP");
    }
    public RunTumbleTail(double p_end_run, double p_end_tumble){
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        this.motion_state = MotionState.TUMBLING;
        this.behaviour_type = "run_tumble";
        this.run_force = Constants.get("FLAGELLAR_FORCE_CONSTANT");
        this.time_step = Constants.get("TIME_STEP");
    }
    public iBehaviour getCopy() {
        RunTumbleTail run_tumble = new RunTumbleTail();
        run_tumble.run_force = run_force;
        run_tumble.p_end_run = p_end_run;
        run_tumble.p_end_tumble = p_end_tumble;
        return run_tumble;
    }

    public void setAgent(iAgent cell){
        super.setAgent(cell);
        tumbleMotion();
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        current_run_force = run_force;

        switch(motion_state) {
            case RUNNING:
                if(Math.random() < p_end_run * time_step)
                    motion_state = MotionState.TUMBLING;
                break;
            case TUMBLING:
                if(Math.random() < p_end_tumble * time_step)
                    motion_state = MotionState.RUNNING;
                break;
            default:
                assert false : motion_state;
        }

        if(motion_state == MotionState.TUMBLING) tumbleMotion();
        if(motion_state == MotionState.RUNNING) runMotion();
    }

    public void setRunForce(double run_force){
        this.run_force = run_force;
    }

    public void tumbleMotion(){
        ArrayList<Geometry> geometries = agent.getFullBody();
        Geometry geometry = geometries.get(geometries.size() - 1);
        geometry.setDirection(Maths.randomUnitVector());
    }

    public void runMotion(){
        ArrayList<Geometry> geometries = agent.getFullBody();
        Geometry geometry = geometries.get(geometries.size() - 1);
        geometry.applyForce(Matrix.scalarMult(run_force, geometry.getDirection()));
    }
}
