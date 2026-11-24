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

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import cx3dp.utilities.Matrix;

/**
 * Created by jonny on 20/10/15.
 */
public class TwitchingMotility2D extends Behaviour {
    enum MotionState {
        RUNNING, TUMBLING
    }

    public MotionState motionState;

    double p_end_run = Constants.get("P_END_RUN");
    double p_end_tumble = Constants.get("P_END_TUMBLE");
    double force_constant;

    /** Conjugation Constructor(s) **/
    public TwitchingMotility2D(){
        motionState = MotionState.RUNNING;
        this.behaviour_type = "twitching";
    }
    public TwitchingMotility2D(double p_end_run, double p_end_tumble){
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        motionState = MotionState.RUNNING;
        this.behaviour_type = "twitching";
    }
    public TwitchingMotility2D(double p_end_run, double p_end_tumble, double force_constant){
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        motionState = MotionState.RUNNING;
        this.behaviour_type = "twitching";
        this.force_constant = force_constant;
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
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

    public void tumbleMotion(){
        agent.getBody().setDirection(Maths.randomUnitVector2D(Axis.X, Axis.Z));
    }

    public void runMotion(){
        Geometry geometry = agent.getBody().getParentGeometry();
        geometry.applyForce(Matrix.scalarMult(force_constant, geometry.getDirection()));
    }

    /** Get a copy of this module **/
    @Override
    public iBehaviour getCopy() {
        return new TwitchingMotility2D(p_end_run, p_end_tumble, force_constant);
    }
}
