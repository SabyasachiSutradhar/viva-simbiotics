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

package simbiotics.library.behaviour.reporter;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;

import java.awt.*;

/**
 * Created by jonny on 30/06/15.
 */
public class BooleanReporter extends Behaviour {

    public String state_id = "";
    public double factor = 10;
    Color colour;
    public BooleanReporter(){
        super("boolean_reporter");
    }
    public BooleanReporter(String state_id){
        this();
        this.state_id = state_id;
    }
    public BooleanReporter(String state_id, double factor){
        this();
        this.state_id = state_id;
        this.factor = factor;
    }

    public void apply(){
        agent.setColor(colour);
    }

    /** Run the module at each iteration **/
    public void run(){
        boolean active = agent.getState(state_id).isActive();
        int r = active ? 180 : 0;
        int g = 80;
        int b = active ? 0 : 190;
        int a = 255;
        colour = new Color(r, g, b, a);
    }

    @Override
    public iBehaviour getCopy() {
        BooleanReporter reporter = new BooleanReporter(state_id, factor);
        reporter.behaviour_id = behaviour_id;
        reporter.inheritance_probability = inheritance_probability;
        return reporter;
    }
}
