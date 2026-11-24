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
import simbiotics.core.model.World;

/**
 * Created by jonny on 26/01/17.
 */
public class ExtracellularChemicalConcentration extends Sample {
    public String chemical_id = "";

    public ExtracellularChemicalConcentration(){}
    public ExtracellularChemicalConcentration(String chemical_id){
        this.chemical_id = chemical_id;
    }

    public double takeSample(){
        double value = (World.getInstance().getTotalExtracellularChemicalQuantity(chemical_id) / World.getInstance().getWorldVolumeAsCubicLength());
        return value;
    }

    public String getID(){
        return chemical_id;
    }
}