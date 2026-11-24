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
import simbiotics.core.model.World;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/17.
 */
public class TotalBiomass extends Sample {
    public String species_id = "";

    public TotalBiomass(){}
    public TotalBiomass(String species_id){
        this.title = species_id;
        this.species_id = species_id;
    }


    public double takeSample(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();

        double total = 0;
        for(iAgent cell : cells){
            if(!species_id.equals(""))
                if(!cell.getAgentType().equals(species_id))
                    continue;
            total += cell.getVolumeOfActiveBiomass();
        }

        return total;
    }

    public String getID(){
        return species_id;
    }
}