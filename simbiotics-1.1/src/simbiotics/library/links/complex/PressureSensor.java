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

import simbiotics.library.links.basic.BindBehaviourActivityToState;

import java.awt.*;

public class PressureSensor extends BindBehaviourActivityToState {

    public double threshold = 0;
    private Color colour;
    private boolean changed = true;

    public PressureSensor(){}
    public PressureSensor(double threshold){
        this.threshold = threshold;
    }

    public PressureSensor(String behaviour_id, String state_id, double threshold){
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.threshold = threshold;
    }
    public PressureSensor(String link_id, String link_type, String behaviour_id, String state_id, double threshold){
        this.link_id = link_id;
        this.link_type = link_type;
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.threshold = threshold;
    }
    public PressureSensor getCopy(){
        return new PressureSensor(behaviour_id, state_id, threshold);
    }

    public void update(){
        if(behaviour.getAgent().getBody().getPressure() > threshold){
            if(!state.isActive())
                changed = true;
            colour = new Color(255, 244, 0, 150);
            state.setActive(true);
        }else{
            if(state.isActive())
                changed = true;
            colour = new Color(255, 145, 232, 150);
            state.setActive(false);
        }

        if(changed){
            behaviour.getAgent().setColor(colour);
            changed = false;
        }
    }

}