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

package simbiotics.library.chemistry;

import simbiotics.core.model.Model;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.geometry.Sphere;

import java.util.ArrayList;

/**
 * Created by jonny on 23/03/16.
 */
public class ChemicalPool extends ChemicalSource {

    /** Constructors and copy **/
    public ChemicalPool(){
        super();
        this.device_type = "chemical_pool";

    }
    public ChemicalPool(double[] position, ChemicalFlux... concentrations){
        super(position, concentrations);
        this.device_type = "chemical_pool";
    }
    public ChemicalPool(double[] position, boolean active, ChemicalFlux... concentrations){
        super(position, active, concentrations);
        this.device_type = "chemical_pool";
    }
    public ChemicalPool(double[] position, ArrayList<ChemicalFlux> concentrations){
        super(position, concentrations);
    }
    public ChemicalPool(double[] position, boolean active, ArrayList<ChemicalFlux> concentrations){
        super(position, active, concentrations);
        this.device_type = "chemical_pool";
    }
    public ChemicalPool(double position_x, double position_y, double position_z, boolean active, ArrayList<ChemicalFlux> concentrations){
        super(position_x, position_y, position_z, active, concentrations);
        this.device_type = "chemical_pool";
    }
    public ChemicalPool getCopy(){
        ChemicalPool pool = new ChemicalPool(position_x, position_y, position_z, active, new ArrayList<>((ArrayList<ChemicalFlux>)fluxes.clone()));;
        pool.device_id = device_id;
        return pool;
    }

    /** Initialise **/
    public void init(Model model){
        geometry = new Sphere(0);
        geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(new double[]{position_x, position_y, position_z}, geometry));
        geometry.setGeometric(false);
    }

    /** Run **/
    public void run(){
        if(!active)
            return;
        for(ChemicalFlux concentration : fluxes)
            geometry.setExtracellularConcentration(concentration.getSpeciesId(), concentration.getRate());
    }
}
