/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples;

import simbiotics.core.objects.BindingSite;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.aggregation.NonSpecific;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.physical_dynamics.InteractionExporter;
import simbiotics.library.exporters.performance_monitoring.IterationTimeExporter;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.loader.MicroscopyLoader;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model21_SBMLMicroscopyLoading extends Model {

    public static void main(String[] args){
        initialise(Model21_SBMLMicroscopyLoading.class);
    }

    public void build(){

        defineWorldSize(184, 184, 9.2);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.0001), new Brownian(0.1), new Friction(10.0))); //new Gravity(5.0), new Brownian(4.0), new Friction(1.0)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());

        defineChemicalSpecies(new Chemical("S1", 2000, 0));
        defineChemicalSpecies(new Chemical("S2", 2000, 0));
        defineChemicalSpecies(new Chemical("S3", 2000, 0));
        defineChemicalSpecies(new Chemical("S4", 2000, 0));

        defineBindingSite(new BindingSite("adhesin_sg"));
        defineBindingSite(new BindingSite("adhesin_am"));
        defineInteraction(new SpecificInteraction("adhesion_sg_am", new Pair("adhesin_sg", "adhesin_am"), new SpringMechanism(70, 100)));

        defineCellBehaviour(new CellAdhesion("adhesin_sg"), "adhesion", "aggregate_sg");
        defineCellBehaviour(new CellAdhesion("adhesin_am"), "adhesion", "aggregate_am");
        defineCellBehaviour(new NonSpecific(100, 3, 40), "non_specific", "non_specific_sg");
        defineCellBehaviour(new NonSpecific(100, 3, 60), "non_specific", "non_specific_am");
        defineCellBehaviour(new ConstantGrowth(0.02), "growth");

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "passive");
        membrane.addSubstanceTransport("S2", "active", -1);
        membrane.addSubstanceTransport("S3", "passive");
        membrane.addSubstanceTransport("S4", "passive");
        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("examples/sbml/basic_reaction2.xml", 1, 0.1), "sbml");

        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("sg", new Color(70, 220, 15, 175), "sphere", "aggregate_sg", "non_specific_sg", "growth", "sbml"));
        defineCellSpecies(new CellSpecies("am", new Color(216, 24, 29, 175), "sphere", "aggregate_am", "non_specific_am", "growth"));

        definePopulation(MicroscopyLoader.generatePopulation("examples/microscopy_images/mixed.csv", new double[]{1024, 1024, 51}, new double[]{92, 92, 4.6}));

        defineExporter(new InteractionExporter("/home/jonny/", 1), "bond_exporter");
        defineExporter(new OD600Exporter("/home/jonny/", 1), "od_exporter");
        defineExporter(new TimersExporter("/home/jonny/", 1), "timers_exporter");
        defineExporter(new IterationTimeExporter("/home/jonny/", 1), "iteration_exporter");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}