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
public class Reporter extends Behaviour {

    public String chemical_id;
    public double factor;
    Color colour;

    public Reporter(String chemical_id){
        this();
        this.chemical_id = chemical_id;
        this.behaviour_type = "reporter";
    }
    public Reporter(String chemical_id, double factor){
        this();
        this.chemical_id = chemical_id;
        this.factor = factor;
        this.behaviour_type = "reporter";
    }
    public Reporter(){
        super("reporter");
    }

    public void apply(){
        agent.setColor(colour);
    }

    /** Run the module at each iteration **/
    public void run(){
        //colour = cell.getGeometry().getColor();
        double gfp = agent.getGeometry().getIntracellularQuantity(chemical_id);
       /* int red = colour.getRed();
        int green = colour.getGreen();
        int blue = colour.getBlue();
        int alpha = colour.getAlpha();*/

        int red = 0;
        int green = 0;
        int blue = 0;
        int alpha = 255;

        green = (int)(gfp * factor);
        green = green > 255 ? 255 : green < 0 ? 0 : green;
        colour = new Color(red, green, blue, alpha);
    }

    @Override
    public iBehaviour getCopy() {
        Reporter reporter = new Reporter(chemical_id, factor);
        reporter.behaviour_id = behaviour_id;
        reporter.inheritance_probability = inheritance_probability;
        return reporter;
    }
}
