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

package simbiotics.library.exporters.sampler.samples;

import simbiotics.plugs.base.Sample;
import simbiotics.core.model.World;

/**
 * Created by jonny on 26/01/17.
 */
public class ExecutionTime extends Sample {
    public ExecutionTime(){
        title = "exec_time";
    }

    public double takeSample(){
        return System.nanoTime() - World.getInstance().getModel().getSimulator().getStartTime();
    }

    public String getID(){
        return "simulation_time (nanoseconds)";
    }
}