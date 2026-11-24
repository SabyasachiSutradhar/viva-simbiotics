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

package simbiotics.library.links.complex;

import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.library.links.basic.BindBehaviourActivityToState;

public class SensorActivation extends BindBehaviourActivityToState {


    // threshold (at which the sensor will activate the state)
    private double threshold;

    /** Constructors and copy **/
    public SensorActivation(){
        super("sensor_activation");
    }
    public SensorActivation(double threshold){
        super("sensor_activation");
        this.threshold = threshold;
    }
    public SensorActivation(String state_id, String behaviour_id, double threshold){
        super("sensor_activation");
        this.state_id = state_id;
        this.behaviour_id = behaviour_id;
        this.threshold = threshold;
    }
    public SensorActivation(String behaviour_id, double threshold, String state_id){
        super("sensor_activation");
        this.state_id = state_id;
        this.behaviour_id = behaviour_id;
        this.threshold = threshold;
    }
    public SensorActivation getCopy(){
        return new SensorActivation(state_id, behaviour_id, threshold);
    }


    /** Update the link (update state activity based on whether sensor has passed threshold) **/
    public void update(){
        //System.out.println("current: " + behaviour.getCell().getGeometry().getExtracellularConcentration(((Sensor)behaviour).getSubstanceId()));
        //System.out.println("threshold: " + threshold);
        if(behaviour.getAgent().getBody().getExtracellularConcentration(((Sensor)behaviour).getSubstanceId()) > threshold)
            state.setActive(true);
        else
            state.setActive(false);

    }

}