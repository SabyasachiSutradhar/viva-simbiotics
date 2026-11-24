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

import simbiotics.library.behaviour.grn.genes.ProteinData;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;

public class ThresholdActivator extends BindStateToBehaviourActivity {

    private double threshold;

    public ThresholdActivator(){
        super("threshold_link");
    }
    public ThresholdActivator(String state_id, double threshold, String behaviour_id){
        super("threshold_link");
        this.state_id = state_id;
        this.behaviour_id = behaviour_id;
        this.threshold = threshold;
    }

    public void update(){
        behaviour.setActive(((ProteinData)behaviour.getAgent().getState(state_id).getValue()).protein < threshold);
    }

    public ThresholdActivator getCopy(){
        return new ThresholdActivator(state_id, threshold, behaviour_id);
    }
}