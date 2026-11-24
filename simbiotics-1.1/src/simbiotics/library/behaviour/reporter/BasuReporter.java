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
public class BasuReporter extends Behaviour {

    public void run(){
        double gfp = agent.getGeometry().getIntracellularQuantity("GFP");

        int g = generateGValue(gfp);
       // System.out.println("GFP: " + gfp);
       // System.out.println("G: " + g);
        Color colour = new Color(100, g, 100, 150);
        agent.setColor(colour);
    }

    public int generateGValue(double gfp){
        return (int) ((((gfp - 0) * (255 - 0)) / (20 - 0)) + 0);
    }
    public void apply() {

    }

    public iBehaviour getCopy(){
        return new BasuReporter();
    }
}
