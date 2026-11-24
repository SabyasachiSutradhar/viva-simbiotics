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

package simbiotics.library.devices.samplers;

import simbiotics.plugs.base.Device;
import simbiotics.core.model.World;

/**
 * Created by jonny on 15/09/15.
 */
public abstract class SamplingDevice extends Device {
    protected double
        start_time,
        end_time,
        dt,
        next_sample_time;

    protected boolean
        finished = false,
        measuring = false,
        take_sample = false;

    public SamplingDevice(){
        super("sampler");
    }

    /** Run the mean squared displacement measurement **/
    public void start(double total_time, double dt){

        // set the variables for the device
        this.start_time = World.getInstance().getWorldTime();
        this.end_time = start_time + total_time;
        this.next_sample_time = start_time + dt;
        this.dt = dt;
        this.finished = false;
        this.measuring = true;
        this.take_sample = true;
    }

    /** Run **/
    public void run(){

        // if sampler is not measuring, exit
        if(!measuring) return;
        take_sample = false;

        // exit function if nothing to execute (not measuring, or not time to take a sample)
        double time = World.getInstance().getWorldTime();

        // if it's not time to take the next sample, exit
        if(time < next_sample_time) return;

        // indicate to the exporter that it is time to record the reading
        take_sample = true;

        // calculate next sample time
        next_sample_time += dt;

        // if the end time has elapsed, stop sampling
        if(time < end_time) return;
        finished = true;
    }

    /** Getters and setters **/
    public boolean isFinished(){
        return finished;
    }
    public boolean takeSample(){ return take_sample; }
}
