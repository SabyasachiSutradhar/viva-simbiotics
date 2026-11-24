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

package simbiotics.library.devices.bactostat;

import simbiotics.library.structures.BacterialFlux;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.plugs.base.Device;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iCellSpecies;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 24/11/15.
 */
public class Bactostat extends Device {

    public ArrayList<BacterialFlux> bacterial_fluxes;
    public ArrayList<EnvironmentInterface> environment_interfaces;
    public double time_step = Constants.get("TIME_STEP");

    /** Constructor(s) **/
    public Bactostat(){
        super("bactostat");
        this.bacterial_fluxes = new ArrayList<>();
        this.environment_interfaces = new ArrayList<>();
    }
    public Bactostat(ArrayList<BacterialFlux> bacterial_fluxes,  EnvironmentInterface... environment_interfaces){
        this();
        this.bacterial_fluxes = new ArrayList<>();
        this.environment_interfaces = new ArrayList<>();
        this.bacterial_fluxes = bacterial_fluxes;
        this.time_step = Constants.get("TIME_STEP");
        for(EnvironmentInterface environment_interface : environment_interfaces)
            addInterfaceBoundary(environment_interface);

    }
    public Bactostat(ArrayList<BacterialFlux> bacterial_fluxes, ArrayList<EnvironmentInterface> environment_interfaces){
        this();
        this.environment_interfaces = new ArrayList<>();
        this.bacterial_fluxes = bacterial_fluxes;
        this.time_step = Constants.get("TIME_STEP");
        this.environment_interfaces = environment_interfaces;
    }
    public Bactostat getCopy(){
        return new Bactostat(new ArrayList<>((ArrayList<BacterialFlux>) bacterial_fluxes.clone()), new ArrayList<>((ArrayList<EnvironmentInterface>) environment_interfaces.clone()));
    }

    public void init(Model model){
        for(EnvironmentInterface environment_interface : environment_interfaces)
            environment_interface.resolveShape();
    }

    public void run(){
        for(BacterialFlux flux : bacterial_fluxes){
            if(Math.random() > flux.getRate() * time_step)
                continue;

            for(EnvironmentInterface environment_interface : environment_interfaces){
                iCellSpecies cell_template = World.getInstance().getCellTemplate(flux.getSpeciesId());
               // double margin = cell_template.getMorphology().getBirthDiameter();
                double[] position = environment_interface.getRandomPosition(Constants.get("SPAWN_BOUNDARY_MARGIN"));
                iAgent cell = cell_template.generateCell(position);

                World.getInstance().addCell(cell);
            }
        }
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
