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
import simbiotics.library.structures.BacterialFlux;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.membrane.Secretor;
import simbiotics.library.devices.bactostat.Bactostat;
import simbiotics.library.devices.biofilm_height.BiofilmHeight;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.exporters.biofilm.height.BiofilmHeightExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 * <p/>
 * [Model3_Biofilm]
 * Model description:
 * <p/>
 * In this model we create two species of bacteria which may form a primitive biofilm.
 * The green species may adhere to the bottom substratum to and form a microcolony, the red species may only adhere to the green species.
 * We start with a well mixed solution of planktonic cells.
 */
public class Tutorial2_BiofilmHeight extends Model {
    public static void main(String[] args){
        initialise(Tutorial2_BiofilmHeight.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 50, 100);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(3));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define substance_b with its diffusion and degradation rates
        defineChemicalSpecies(new Chemical("substance_b", 50, 0.5));
        defineChemicalSpecies(new Chemical("acid", 50, 0.5));

        // define the binding sites
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction_a_a", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction_b_b", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction_a_boundary", new Pair("adhesin_a", "boundary_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "adhesion_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "adhesion_b");

        // define the secretor which species_a has to secrete substance_b, it has a secretion rate of 100 and is initially inactive
        defineCellBehaviour(new Secretor("substance_b", 100, false), "secrete_substance_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(0.002), "growth_a");
        ReactionKineticGrowth dependent_growth = new ReactionKineticGrowth();
        KineticReaction growth_reaction = new KineticReaction("growth_reaction", new MonodKinetic("substance_b", 0.5));
        dependent_growth.addReaction(growth_reaction);
        defineCellBehaviour(dependent_growth, "growth_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9), "adhesion_a", "growth_a", "secrete_substance_b"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.2), "adhesion_b", "growth_b"));

        // define the cell populations
        definePopulation("species_a", 25);
        definePopulation("species_b", 25);

        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("acid", 0.01));

        // set up the fluxes used for the bactostat
        ArrayList<BacterialFlux> bacteria_flux = new ArrayList<>();
        bacteria_flux.add(new BacterialFlux("species_a", 0.6));
        bacteria_flux.add(new BacterialFlux("species_b", 0.4));

        // define up the chemostat and bactostat devices with their respective fluxes
        defineDevice(new Chemostat(chemical_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "chemostat");
        defineDevice(new Bactostat(bacteria_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "bactostat");

        // define the biofilm height measuring device
        defineDevice(new BiofilmHeight(2, 2), "biofilm_height");

        // define the biofilm height exporter
        defineExporter(new BiofilmHeightExporter(25), "biofilm_height_exporter");
    }
}
