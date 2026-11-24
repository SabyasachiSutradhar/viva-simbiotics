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

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

/**
 * Created by jonny on 26/01/17.
 */
public class CellChemicalConcentration extends Sample {
    public String chemical_id = "";
    public String cell_name = "";
    public iAgent cell = null;

    public CellChemicalConcentration(){}
    public CellChemicalConcentration(String chemical_id){
        this(chemical_id, null);
    }
    public CellChemicalConcentration(String chemical_id, String cell_name){
        this.chemical_id = chemical_id;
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
        Chemical chemical = cell.getGeometry().getIntracellularChemicals().get(chemical_id);
        if(chemical == null)
            return  0;
        return chemical.getConcentration(cell.getGeometry());
    }

    public iAgent getRandomCell(){
        return World.getInstance().getCellList().get((int)(Math.random() * World.getInstance().getCellList().size()));
    }

    public String getID(){
        return chemical_id;
    }
}