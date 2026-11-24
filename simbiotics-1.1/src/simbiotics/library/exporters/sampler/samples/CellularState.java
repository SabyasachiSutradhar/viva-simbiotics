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

/**
 * Created by jonny on 26/01/17.
 */
public class CellularState extends Sample {
    public String state_id = "";
    public String cell_name = "";
    protected iAgent cell = null;

    public CellularState(){}
    public CellularState(String state_id){
        this(state_id, null);
    }
    public CellularState(String state_id, String cell_name){
        this.state_id = state_id;
        this.cell_name = cell_name;
    }

    public double takeSample(){
        if(cell == null){
            if(cell_name == null)
                cell = getRandomCell();
            else
                cell = World.getInstance().getCell(cell_name);
        }

        if(cell == null)
            return 0;

        iState state = cell.getState(state_id);
        if(state == null)
            return 0;

        if(!state.hasData())
            return state.isActive() ? 1 : 0;
        return (double)state.getValue();
    }

    public iAgent getRandomCell(){
        if(World.getInstance().getCellList().size() == 0)
            return null;
        return World.getInstance().getCellList().get((int)(Math.random() * World.getInstance().getCellList().size()));
    }

    public String getID(){
        return state_id;
    }
}