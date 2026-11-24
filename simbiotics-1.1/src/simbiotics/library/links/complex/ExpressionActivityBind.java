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

import simbiotics.library.behaviour.grn.genes.MrnaProteinData;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;

public class ExpressionActivityBind extends BindStateToBehaviourActivity {

    private double threshold;

    public ExpressionActivityBind(){
        super("expression_link");
    }
    public ExpressionActivityBind(String state_id, double threshold, String behaviour_id){
        super("expression_link");
        this.state_id = state_id;
        this.behaviour_id = behaviour_id;
        this.threshold = threshold;
    }

    public void update(){
        behaviour.setActive(((MrnaProteinData)state.getValue()).mrna > threshold);
    }

    public ExpressionActivityBind getCopy(){
        return new ExpressionActivityBind(state_id, threshold, behaviour_id);
    }
}