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

package simbiotics.library.protocol;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iProtocol;
import simbiotics.core.model.World;
import simbiotics.utils.files.FileManager;
import simbiotics.core.engine.Constants;
import simbiotics.utils.resolvers.MechanismResolver;

import java.io.IOException;

/**
 * Created by jonny on 06/02/17.
 */
public class StandardInitialisationProtocol implements iProtocol {

    public StandardInitialisationProtocol(){}

    public void execute(Object... inputs){
        if(!(inputs[0] instanceof World)){
            System.out.println("StandardInitialisationProtocol.execute(World, Model) : Error! First input needs to be an object of type World");
            return;
        }

        World world = (World)inputs[0];

        if(!(inputs[1] instanceof Model)){
            System.out.println("StandardInitialisationProtocol.execute(World, Model) : Error! Second input needs to be an object of type Model");
            return;
        }

        Model model = (Model)inputs[1];

        // resolve all of the interaciton mechanisms
        MechanismResolver.resolveAllMechanisms();

        // create the results directory
        FileManager.createDirectoryIfNonExistent(SimbioticsConfig.results_dir);

        world.setModel(model);
        world.runInitialConditions();
        model.initialiseState();
        if(SimbioticsConfig.launch_mode.equals("json") || SimbioticsConfig.launch_mode.equals("java") || SimbioticsConfig.launch_mode.equals("")){
            world.spawnPopulations();
          //  world.applyEncodings();
        }
        world.time_step = Constants.get("TIME_STEP");
        world.clearInitialCellContainers();
        world.initialiseExporters();
        world.initialiseDevices();
        world.initialiseChemicalInterfaces();


        if(world.getPhysicsSolver().is2D()){
            for(Geometry geometry : world.getGeometryList())
                geometry.mass_location[world.getPhysicsSolver().getAxis().ordinal()] = world.getPhysicsSolver().getPlane();
        }


        // copy the parameter file and model file to the results folder
        try{
            if(SimbioticsConfig.parameters != null){
                if(SimbioticsConfig.parameters != ""){
                    String[] params = SimbioticsConfig.parameters.split("/");
                    String parameter_file = params[params.length - 1];
                    FileManager.copyFile(SimbioticsConfig.parameters, SimbioticsConfig.results_dir + "/" + parameter_file);
                }
            }
            FileManager.saveModelFile(model.getClass());

        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
