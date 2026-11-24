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

package simbiotics.library.behaviour.metabolism._testing;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 04/12/16
 */
public class ConstantCapsularGrowth extends Behaviour {


    public double growth_rate;
    public double deviation;
    protected double delta_mass;

    /** Constructor(s) and copy **/
    public ConstantCapsularGrowth(){
        this.behaviour_type = "constant_capsularr_growth";
        setActive(true);
    }
    public ConstantCapsularGrowth(double growth_rate){
        this(growth_rate,  Constants.get("DEFAULT_GROWTH_DEVIATION"));
    }
    public ConstantCapsularGrowth(double growth_rate, double deviation){
        this();
        this.growth_rate = growth_rate;
        this.deviation = deviation;
    }
    public ConstantCapsularGrowth getCopy(){
        return new ConstantCapsularGrowth(growth_rate, deviation);
    }

    /** Run this cell internal (store results for a synchronous update) **/
    public void run(){
        delta_mass =  Constants.get("TIME_STEP") * (growth_rate - (growth_rate * deviation) + (Math.random() * (2 * growth_rate * deviation)));
    }

    /** Update all of the cells synchronously **/
    public void apply(){
        CapsularBody body = (CapsularBody) agent.getBody();
        body.changeMassByAmount(delta_mass);
    }

    /** Divide the internal on mitosis **/
    public iBehaviour divide(double volume_ratio, double[] dir){
        return new ConstantCapsularGrowth();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
