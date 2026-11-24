/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model9_SBMLIntegration extends Model {

    public static void main(String[] args){
        initialise(Model9_SBMLIntegration.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("S1", 2000, 0));
        defineChemicalSpecies(new Chemical("S2", 2000, 0));
        defineChemicalSpecies(new Chemical("S3", 2000, 0));
        defineChemicalSpecies(new Chemical("S4", 2000, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "passive");
        membrane.addSubstanceTransport("S2", "active", -1);
        membrane.addSubstanceTransport("S3", "passive");
        membrane.addSubstanceTransport("S4", "passive");
        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("/home/jonny/university/sbml_models/mine/basic_reaction2.xml", 1, 0.1), "sbml");
        defineCellBehaviour(new RunTumbleProportionalNeighbours(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, new Sphere(1.1), "run_tumble", "membrane", "sbml"));
        defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new ChemicalFlux("S1", 500)), "s1_source");
        definePopulation("cell", 100);

    }
}
