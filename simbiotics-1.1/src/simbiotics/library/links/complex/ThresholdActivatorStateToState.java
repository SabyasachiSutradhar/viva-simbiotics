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

import simbiotics.core.objects.PhysicalBond;
import simbiotics.library.links.basic.StateStateLink;

public class ThresholdActivatorStateToState extends StateStateLink {

    private double threshold;

    public ThresholdActivatorStateToState(){
        super("threshold_link");
    }
    public ThresholdActivatorStateToState(String state_a_id, double threshold, String state_b_id){
        super("threshold_link");
        this.state_a_id = state_a_id;
        this.state_b_id = state_b_id;
        this.threshold = threshold;
    }

    boolean more_than_threhold = false;
    public void update(){
        more_than_threhold = ((double)cell.getState(state_a_id).getValue()) > threshold;

        state_b.setActive(more_than_threhold);
    }

    public ThresholdActivatorStateToState getCopy(){

        if(cell != null)
          if(!more_than_threhold)
             for(PhysicalBond bond : cell.getBody().getPhysicalBonds())
                 bond.destroy();

        return new ThresholdActivatorStateToState(state_a_id, threshold, state_b_id);
    }
}