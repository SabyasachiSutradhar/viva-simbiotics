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

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.tools.Cloner;

/**
 * Created by jonny on 20/10/15.
 */
public class RunTumble extends Behaviour {
    enum MotionState {
        RUNNING, TUMBLING
    }


    public double p_end_run = 0.25;
    public double p_end_tumble = 0.35;
    public double run_force = 5;
    private double[] direction = Maths.randomUnitVector();
    private double time_step;

    private MotionState motion_state = MotionState.TUMBLING;
    /** Conjugation Constructor(s) **/
    public RunTumble(){
        super("run_tumble");
        motion_state = MotionState.TUMBLING;
    }
    public RunTumble(double p_end_run, double p_end_tumble){
        this();
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        this.behaviour_type = "run_tumble";
        this.run_force = Constants.get("FLAGELLAR_FORCE_CONSTANT");
    }
    public iBehaviour getCopy() {
        RunTumble run_tumble = new RunTumble();
        run_tumble.run_force = run_force;
        run_tumble.p_end_run = p_end_run;
        run_tumble.p_end_tumble = p_end_tumble;
        run_tumble.motion_state = motion_state;
        return Cloner.cloneBehaviour(run_tumble, this);
    }

    public void apply(){
        if(motion_state.equals(MotionState.TUMBLING))
            tumbleMotion();
        if(motion_state.equals(MotionState.RUNNING))
            runMotion();
    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        switch(motion_state) {
            case RUNNING:
                if(Math.random() < p_end_run * time_step)
                    motion_state = MotionState.TUMBLING;
                break;
            case TUMBLING:
                if(Math.random() < p_end_tumble * time_step)
                    motion_state = MotionState.RUNNING;
                break;
        }
    }


    public void setAgent(iAgent agent){
        super.setAgent(agent);
        time_step = Constants.get("TIME_STEP");
    }
    public void setRunForce(double run_force){
        this.run_force = run_force;
    }

    public void tumbleMotion(){
        direction = Maths.randomUnitVector();
    }

    public void runMotion(){
        Geometry geometry = agent.getBody().getParentGeometry();
        geometry.applyForce(Matrix.scalarMult(run_force, direction));
    }

}
