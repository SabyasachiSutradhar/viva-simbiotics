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

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import cx3dp.utilities.Matrix;

/**
 * Created by jonny on 20/10/15.
 */
public class RunTumbleProportionalNeighbours extends Behaviour {
    enum MotionState {
        RUNNING, TUMBLING
    }

    public MotionState motionState;

    double p_end_run = Constants.get("P_END_RUN");
    double p_end_tumble = Constants.get("P_END_TUMBLE");
    double run_force;
    double current_run_force;

    /** Conjugation Constructor(s) **/
    public RunTumbleProportionalNeighbours(){
        motionState = MotionState.RUNNING;
        this.behaviour_type = "run_tumble";
        this.run_force = Constants.get("FLAGELLAR_FORCE_CONSTANT");
    }
    public RunTumbleProportionalNeighbours(double p_end_run, double p_end_tumble){
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        motionState = MotionState.RUNNING;
        this.behaviour_type = "run_tumble";
        this.run_force = Constants.get("FLAGELLAR_FORCE_CONSTANT");
    }
    public iBehaviour getCopy() {
        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours();
        run_tumble.run_force = run_force;
        run_tumble.p_end_run = p_end_run;
        run_tumble.p_end_tumble = p_end_tumble;
        return run_tumble;
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        double range_factor = 4.5;

        double num_of_neighbours_within_10r = agent.getBody().getNeighboringPhysicalNodes(range_factor * agent.getBody().getRadius()).size();

        current_run_force = run_force / ((Math.pow(2, num_of_neighbours_within_10r) * 0.01) + 0.99);

        current_run_force = run_force + (run_force - current_run_force);


        switch(motionState) {
            case RUNNING:
                if(Math.random() < p_end_run * Constants.get("TIME_STEP"))
                    motionState = MotionState.TUMBLING;
                break;
            case TUMBLING:
                if(Math.random() < p_end_tumble * Constants.get("TIME_STEP"))
                    motionState = MotionState.RUNNING;
                break;
            default:
                assert false : motionState;
        }

        if(motionState == MotionState.TUMBLING) tumbleMotion();
        if(motionState == MotionState.RUNNING) runMotion();
    }

    public void setRunForce(double run_force){
        this.run_force = run_force;
    }

    public void tumbleMotion(){
        agent.getBody().setDirection(Maths.randomUnitVector());
    }

    public void runMotion(){
        Geometry geometry = agent.getBody().getParentGeometry();
        geometry.applyForce(Matrix.scalarMult(current_run_force, geometry.getDirection()));
    }

}
