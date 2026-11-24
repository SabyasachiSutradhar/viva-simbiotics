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

package simbiotics.visualisation.renderer.modulator;

import java.awt.*;

/**
 * Created by jonny on 08/03/17.
 */
public class PressureToColourModulator implements iModulator {

    double factor = 1;
    public PressureToColourModulator(double factor){
        this.factor = factor;
    }

    public Object modulate(Object input, Object output){
        double pressure = Double.valueOf((String)input);
        int r = 10;
        int g = 10;
        int b = 10;
        int a = 255;

        r += (factor * pressure);
        r = r > 255 ? 255 : r;

        return new Color(r, g, b, a);

    }
}
