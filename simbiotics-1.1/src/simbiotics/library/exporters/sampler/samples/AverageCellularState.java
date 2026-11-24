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

package simbiotics.library.exporters.sampler.samples;

import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/17.
 */
public class AverageCellularState extends Sample {
    public String state_id = "";

    public AverageCellularState(){}
    public AverageCellularState(String state_id){

        this.state_id = state_id;
    }


    public double takeSample(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();

        double total = 0;
        double n = 0;
        for(iAgent cell : cells){
            if(!cell.getStates().hasState(state_id))
                continue;

            iState state = cell.getState(state_id);
            if(!state.hasData())
                total += state.isActive() ? 1 : 0;
            else
                total += (double)state.getValue();
            n++;
        }

        return total / n;
    }

    public String getID(){
        return state_id;
    }
}