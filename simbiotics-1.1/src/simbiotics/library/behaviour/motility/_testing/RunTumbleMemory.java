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
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import cx3dp.utilities.Matrix;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 20/10/15.
 */
public class RunTumbleMemory extends Behaviour {

    enum MotionState {
        RUNNING, TUMBLING;
    }

    public MotionState motion_state;

    public HashMap<String, double[]> memory;
    public double p_end_run = Constants.get("P_END_RUN");
    public double p_end_tumble = Constants.get("P_END_TUMBLE");
    public double last_update;
    public double time_step;

    /** Conjugation Constructor(s) **/
    public RunTumbleMemory(){
        this.behaviour_type = "run_tumble";
        this.motion_state = MotionState.TUMBLING;
        this.memory = new HashMap<>();
        this.time_step = 1;
        this.last_update = World.getInstance().getWorldTime();
    }
    public RunTumbleMemory(double p_end_run, double p_end_tumble){
        this.behaviour_type = "run_tumble";
        this.p_end_run = p_end_run;
        this.p_end_tumble = p_end_tumble;
        this.motion_state = MotionState.TUMBLING;
        this.memory = new HashMap<>();
        this.time_step = Constants.get("TIME_STEP");
        this.last_update = World.getInstance().getWorldTime();
    }
    public iBehaviour getCopy() {
        RunTumbleMemory run_tumble = new RunTumbleMemory(p_end_run, p_end_tumble);
        for(String substance_id : memory.keySet())
            run_tumble.addSubstanceAttractant(substance_id);
        return run_tumble;
    }

    public void apply(){

    }

    public void rememberConcentration(String substance_id){
        double[] substance_memory = memory.get(substance_id);


        for(int i = substance_memory.length-1; i > 0; i--)
            substance_memory[i] = substance_memory[i - 1];

        substance_memory[0] = agent.getBody().getSheppardConcentration(substance_id);
        memory.put(substance_id, substance_memory);
    }

    double desired_conc = 0.5;

    public void calculateProbabilities(){
        if(getGradient() == 1){

            System.out.print("ascending");
            for(Map.Entry<String, double[]> memory_entry : memory.entrySet())
                System.out.println(memory_entry.getKey() + "\t" + memory_entry.getValue()[0] + ", " + memory_entry.getValue()[1] + ", " + memory_entry.getValue()[2]);
            System.out.println();

            p_end_run = 20;
            p_end_tumble = 80;
            agent.setColor(new Color(185, 200, 67, 150));
        }else if(getGradient() == -1){

            System.out.print("descending");
            for(Map.Entry<String, double[]> memory_entry : memory.entrySet())
                System.out.println(memory_entry.getKey() + "\t" + memory_entry.getValue()[0] + ", " + memory_entry.getValue()[1] + ", " + memory_entry.getValue()[2]);
            System.out.println();

            p_end_run = 20;
            p_end_tumble = 30;
            agent.setColor(new Color(200, 0, 33, 150));
        }

        if(agent.getBody().getExtracellularConcentration("oxygen") >= desired_conc){

            p_end_tumble = 0.0;
            p_end_run = 100.0;
            agent.setColor(new Color(10, 10, 200, 150));
        }
    }

    /**
     * Get the gradient characteristic the cell is currently experiencing based on its memory.
     * It checks the last N memories of substance concentrations, and returns 1 if it's ascending any gradient, 0 if it's static in all gradients
     * and -1 it's descending a gradient
     *
     * @return  The gradient value (1 = ascending, 0 = static, -1 = descending)
     */
    public int getGradient(){
        boolean ascending = false;
        boolean descending = false;
        for(Map.Entry<String, double[]> memory_entry : memory.entrySet()){
            double[] substance_memory = memory_entry.getValue();
            for(int i = 0; i < substance_memory.length-1; i++){
                if(substance_memory[i] < substance_memory[i + 1])
                    ascending = true;
                else if(substance_memory[i] > substance_memory[i + 1])
                    descending = true;
            }
            if(ascending)
                break;
        }
        return ascending ? 1 : descending ? -1 : 0;
    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time > last_update + 0.5){
            for(String substance_id : memory.keySet())
                rememberConcentration(substance_id);
            last_update = time;

        }

        calculateProbabilities();
        switch(motion_state){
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

        if(motion_state == MotionState.TUMBLING)
            tumbleMotion();
        if(motion_state == MotionState.RUNNING)
            runMotion();
    }

    public void tumbleMotion(){
        agent.getBody().setDirection(Maths.randomUnitVector());
    }

    public void runMotion(){
        Geometry geometry = agent.getGeometry();
        double[] force = Matrix.scalarMult(20, geometry.getDirection());
        geometry.applyForce(force);
    }
    public void addSubstanceAttractant(String substance_id){
        memory.put(substance_id, new double[3]);
    }
}
