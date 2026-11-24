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
public class TubularNutrientGrowth extends Behaviour {


    public double growth_rate;
    public double deviation;
    protected double delta_length;

    /** Constructor(s) and copy **/
    public TubularNutrientGrowth(){
        this.behaviour_type = "constant_tubular_nutrient_growth";
        setActive(true);
    }
    public TubularNutrientGrowth(double growth_rate){
        this(growth_rate,  Constants.get("DEFAULT_GROWTH_DEVIATION"));
    }
    public TubularNutrientGrowth(double growth_rate, double deviation){
        this();
        this.growth_rate = growth_rate;
        this.deviation = deviation;
    }
    public TubularNutrientGrowth getCopy(){
        return new TubularNutrientGrowth(growth_rate, deviation);
    }

    /** Run this cell internal (store results for a synchronous update) **/
    public void run(){
        CapsularBody body = (CapsularBody) agent.getBody();
        if(body.getLength() >= (2 * body.getBirthLength() + (2 * body.getRadius())))
            agent.divide();
        else
            grow();
    }

    /** Calculate the growth of the cell **/
    public void grow(){
        double half_sat = 0.01;
        double concentration = agent.getGeometry().getExtracellularConcentration("food");
        double current_growth_rate = growth_rate * (concentration / (half_sat + concentration));
        double consume = 0.002;
        consume = consume > concentration ? concentration : consume;
        agent.getGeometry().modifyExtracellularQuantity("food", -consume);
        delta_length = current_growth_rate - (current_growth_rate * deviation) + (Math.random() * (2 * current_growth_rate * deviation));
    }

    /** Update all of the cells synchronously **/
    public void apply(){
        CapsularBody body = (CapsularBody) agent.getBody();
        body.addLength(delta_length);
    }

    public void divide(){

    }

    /** Divide the internal on mitosis **/
    public iBehaviour divide(double volume_ratio, double[] dir){
        return new TubularNutrientGrowth();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
