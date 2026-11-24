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

package simbiotics.library.behaviour.death;

import simbiotics.plugs.base.Behaviour;

/**
 * Created by jonny on 30/06/15.
 */
public class PressureDeath extends Behaviour {

    public double threshold = 1.0;

    private boolean kill_cell;

    /** Conjugation Constructor(s) **/
    public PressureDeath(){}
    public PressureDeath(double threshold){
        super();
        this.threshold = threshold;
        this.kill_cell = false;
    }

    public void apply(){
        if(kill_cell)
            agent.kill();
    }

    /** Run the module at each iteration **/
    public void run(){
        if(agent.getBody().getPressure() > threshold)
            kill_cell = true;
    }

    /** Get a copy of this module **/
    public PressureDeath getCopy() {
        PressureDeath pressure = new PressureDeath(threshold);
        pressure.inheritance_probability = inheritance_probability;
        pressure.behaviour_id = behaviour_id;
        return pressure;
    }
}
