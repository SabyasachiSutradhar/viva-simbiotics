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

package simbiotics.library.devices.chemostat;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.plugs.base.Device;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.Cloner;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 24/11/15.
 */
public class Chemostat extends Device {

    public ArrayList<ChemicalFlux> chemical_fluxes;
    public ArrayList<EnvironmentInterface> environment_interfaces;
    public double time_step = Constants.get("TIME_STEP");

    /** Constructor(s) **/
    public Chemostat(){
        super("chemostat");
        this.chemical_fluxes = new ArrayList<>();
        this.environment_interfaces = new ArrayList<>();
    }
    public Chemostat(ArrayList<ChemicalFlux> chemical_fluxes, EnvironmentInterface... environment_interfaces){
        this();
        this.chemical_fluxes = chemical_fluxes;
        this.environment_interfaces = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
        for(EnvironmentInterface environment_interface : environment_interfaces)
            addInterfaceBoundary(environment_interface);

    }
    public Chemostat(ArrayList<ChemicalFlux> chemical_fluxes, ArrayList<EnvironmentInterface> environment_interfaces){
        this();
        this.environment_interfaces = new ArrayList<>();
        this.chemical_fluxes = chemical_fluxes;
        this.time_step = Constants.get("TIME_STEP");
        this.environment_interfaces = environment_interfaces;

    }
    public Device getCopy(){
        ArrayList<ChemicalFlux> new_fluxes = new ArrayList<>();
        for(ChemicalFlux flux : chemical_fluxes)
            new_fluxes.add(flux.getCopy());

        ArrayList<EnvironmentInterface> new_enviroment_interfaces = new ArrayList<>();
        for(EnvironmentInterface env_interface : environment_interfaces)
            new_enviroment_interfaces.add(env_interface.getCopy());
        return Cloner.cloneDevice(new Chemostat(new_fluxes, new_enviroment_interfaces), this);
    }

    public void init(Model model){
        for(EnvironmentInterface environment_interface : environment_interfaces)
            environment_interface.resolveShape();
    }

    public void run(){

        for(EnvironmentInterface environment_interface : environment_interfaces)
            for(ChemicalFlux flux : chemical_fluxes)
                for(AbstractDiffusionNode node : DiffusionNodeManager.getInstance().getNodesAtInterface(environment_interface))
                    node.changeChemicalQuantity(flux.getSpeciesId(), flux.getRate() * node.getCrossSection(environment_interface));

    }

    public void addInterfaceBoundary(EnvironmentInterface environment_interface){
        if(environment_interfaces == null)
            environment_interfaces = new ArrayList<>();
        environment_interfaces.add(environment_interface);
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }
}
