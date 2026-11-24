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

package simbiotics.examples.additionals;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.devices.optical_density.Spectrophotometer;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Tutorial1_AggregationOpticalDensity extends Model {
    public static void main(String[] args){
        initialise(Tutorial1_AggregationOpticalDensity .class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 90)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregate_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.5), "aggregate_b"));

        // define the optical density device
        defineDevice(new Spectrophotometer(), "spectrophotometer");

        // define the optical density
        defineExporter(new OD600Exporter(10), "od600_data");

        // define the periodic writing of export buffer to the file
        defineSchedule(new ExportPeriodically(51), "export_program");

        // define the cell populations
        definePopulation("species_a", 500);
        definePopulation("species_b", 500);
    }
}
