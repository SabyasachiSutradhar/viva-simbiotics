/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.structures.ComplexReaction;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1aa_GillespieTest extends Model {
    public static void main(String[] args){
        initialise(Model1aa_GillespieTest.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell behaviour module which implements cell-adhesin functionality
        GillespieReactions reactions = new GillespieReactions();
        reactions.addSpecies("E");
        reactions.addSpecies("S");
        reactions.addSpecies("Q");
        reactions.addSpecies("ESQ");

        ComplexReaction create_e = new ComplexReaction("create_e", 0.1);
        create_e.addProduct("E", 1);
        ComplexReaction create_s = new ComplexReaction("create_s", 0.08);
        create_s.addProduct("S", 1);
        ComplexReaction create_q = new ComplexReaction("create_q", 0.02);
        create_q.addProduct("Q", 1);
        ComplexReaction degrade_s = new ComplexReaction("degrade_s", 0.001);
        degrade_s.addReactant("S", 1);
        ComplexReaction degrade_e = new ComplexReaction("degrade_e", 0.0004);
        degrade_e.addReactant("E", 1);
        ComplexReaction degrade_esq = new ComplexReaction("degrade_esq", 0.00001);
        degrade_esq.addReactant("ESQ", 1);
        ComplexReaction complex = new ComplexReaction("complex", 0.01);
        complex.addReactant("E", 1);
        complex.addReactant("S", 1);
        complex.addReactant("Q", 1);
        complex.addProduct("ESQ", 1);

        reactions.addReaction(create_e);
        reactions.addReaction(create_s);
        reactions.addReaction(create_q);
        reactions.addReaction(degrade_s);
        reactions.addReaction(degrade_e);
        reactions.addReaction(degrade_esq);
        reactions.addReaction(complex);

        defineCellBehaviour(reactions, "reactions");

        States states = new States();
        states.add(new Species("E", 10.0));
        states.add(new Species("S", 10.0));
        states.add(new Species("Q", 10.0));
        states.add(new Species("ESQ", 10.0));

        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, "sphere", "reactions"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define the cell populations
        definePopulation("species_a", 50);
        definePopulation("species_b", 50);

        Sampler sample_exporter = new Sampler("/home/jonny/desktop/", 1);
        sample_exporter.addSample(new AverageCellularState("E"), "E");
        sample_exporter.addSample(new AverageCellularState("S"), "S");
        sample_exporter.addSample(new AverageCellularState("Q"), "Q");
        sample_exporter.addSample(new AverageCellularState("ESQ"), "ESQ");
        defineExporter(sample_exporter, "sampplesbro");
    }
}
