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

package simbiotics.library.behaviour.membrane;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;
import simbiotics.library.structures.MembraneFlux;

import java.util.ArrayList;

public class Membrane extends Behaviour {
    public double time_step = Constants.get("TIME_STEP");
    public ArrayList<MembraneFlux> membrane_fluxes = new ArrayList<>();
    public boolean install_chemicals = true;

	/** Constructors and copy **/
	public Membrane(){
        this.behaviour_type = "membrane";
        this.time_step = Constants.get("TIME_STEP");
	}
    public Membrane(boolean install_chemicals){
        this();
        this.install_chemicals = install_chemicals;
    }


    public iBehaviour getCopy() {
        Membrane membrane_transport = new Membrane();
        membrane_transport.behaviour_id = behaviour_id;
        membrane_transport.inheritance_probability = inheritance_probability;
        membrane_transport.install_chemicals = install_chemicals;

        for(MembraneFlux flux : membrane_fluxes)
            membrane_transport.membrane_fluxes.add(flux.getCopy());
        return membrane_transport;
    }

	public void apply(){
        if(membrane_fluxes.size() > 0)
            for(MembraneFlux flux : membrane_fluxes)
                flux.apply();
    }

    public void setAgent(iAgent cell){
        this.agent = cell;
        if(install_chemicals)
            cell.installAllWorldChemicals();
    }

	public void run(){
        for(MembraneFlux flux : membrane_fluxes)
            flux.run(getAgent(), time_step);
	}

    public void addSubstanceTransport(String chemical_id, double permeation_coefficient, boolean osmotic, boolean poisson, boolean interpolated){
        for(MembraneFlux flux : membrane_fluxes)
            if(flux.getSpeciesId().equals(chemical_id))
                return;
        membrane_fluxes.add(new MembraneFlux(chemical_id, permeation_coefficient, osmotic, poisson, interpolated));
    }

    public void addSubstanceTransport(String chemical_id, String transport_type){
        Chemical chemical = World.getInstance().getChemicalMap().get(chemical_id);
        if(chemical == null)
            return;
        addSubstanceTransport(chemical_id, transport_type, chemical.getDiffusionConstant());
    }

    public void addSubstanceTransport(String chemical_id, String transport_type, double permeation_coefficient){
        boolean osmotic = false;
        boolean poisson = false;
        boolean interpolated = false;

        if(transport_type.toLowerCase().equals("passive"))
            osmotic = true;

        if(!World.getInstance().getChemicalMap().containsKey(chemical_id)){
            System.out.println("Error ! The chemical [ "+chemical_id+" ] which can be transported across the membrane could not be found in the model definition.");
            System.err.println("Error ! The chemical [ "+chemical_id+" ] which can be transported across the membrane could not be found in the model definition.");
            return;
        }

        addSubstanceTransport(chemical_id, permeation_coefficient, osmotic, poisson, interpolated);

    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){

    }
}