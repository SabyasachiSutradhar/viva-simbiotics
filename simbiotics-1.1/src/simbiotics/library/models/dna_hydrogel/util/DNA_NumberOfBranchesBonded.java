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

package simbiotics.library.models.dna_hydrogel.util;

import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.plugs.base.Sample;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/17.
 */
public class DNA_NumberOfBranchesBonded extends Sample {

    public DNA_NumberOfBranchesBonded(){

    }


    public double takeSample(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();
        ArrayList<Integer> registered = new ArrayList<>();
        int count = 0;

        for(iAgent cell : cells){
            if(!cell.getAgentType().equals("branch"))
                continue;

            if(registered.contains(cell.getID()))
                continue;

            if(!hasHybridised(cell))
                continue;

            registered.add(cell.getID());
            count++;
        }

        return count;
    }

    public boolean hasHybridised(iAgent cell){
        ArrayList<Geometry> full_body = cell.getFullBody();

        for(Geometry geometry : full_body){
            for(PhysicalBond bond : geometry.getPhysicalBonds()){
                if(bond.getBondType().equals("internal_bond")){
                    Geometry e = bond.getOppositeGeometry(geometry);
                    for(PhysicalBond interaction : e.getPhysicalBonds())
                        if(interaction.getBondType().equals("cell_cell"))
                            return true;
                }
            }
        }

        return false;
    }

    public String getID(){
        return "branches_bonded";
    }
}