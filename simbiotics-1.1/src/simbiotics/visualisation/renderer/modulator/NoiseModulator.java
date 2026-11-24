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

/**
 * Created by jonny on 08/03/17.
 */
public class NoiseModulator implements iModulator {
    double value;
    double cv;

    public NoiseModulator(double value, double cv){
        this.value = value;
        this.cv = cv;
    }

    public Object modulate(Object input, Object output){
        return value - cv + (2 * cv * Math.random());
    }
}