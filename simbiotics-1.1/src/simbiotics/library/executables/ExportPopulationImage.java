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

package simbiotics.library.executables;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.World;
import simbiotics.plugs.interfaces.iExecutable;
import simbiotics.library.exporters.imaging.PopulationImageExporter;

import java.awt.event.KeyEvent;

/**
 * Created by jonny on 07/02/16.
 */
public class ExportPopulationImage implements iExecutable<KeyEvent> {

    @Override
    public void execute(KeyEvent post){
        System.out.println("Exporting a population image...");

        // get the population image exporter from the world
        PopulationImageExporter population_image_exporter = (PopulationImageExporter)World.getInstance().getExporter("population_image");

        // if no population image exporter has been defined - then create, define and initialise one
        if(population_image_exporter == null){
            population_image_exporter = new PopulationImageExporter(SimbioticsConfig.results_dir, 0, false);
            World.getInstance().installExporter(population_image_exporter, "population_image");
            population_image_exporter.init(World.getInstance().getModel());
        }

        // encode the population image
        population_image_exporter.encodeImage();

        // export
        population_image_exporter.finish();
        System.out.println("...finished exporting a population image!");
    }
}
