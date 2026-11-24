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

package simbiotics.core.objects;

import simbiotics.utils.maths.Volume;

/**
 * Created by jonny on 14/12/15.
 */
public class Biomass implements Volume {

    /* State to describe if biomass is inert, and its volume **/
    public boolean inert;
    public double volume;

    /** Constructor **/
    public Biomass(){
        this(false, 0);
    }
    public Biomass(boolean inert){
        this(inert, 0);
    }
    public Biomass(double volume){
        this(true, volume);
    }
    public Biomass(boolean inert, double volume){
        setInert(inert);
        setVolume(volume);
    }

    /** Getters and setters **/
    public double getVolume(){
        return volume;
    }
    public void setVolume(double volume){
        this.volume = volume;
    }
    public void changeVolume(double volume){
        this.volume += volume;
    }
    public boolean isInert(){
        return inert;
    }
    public void setInert(boolean inert){
        this.inert = inert;
    }
}
