/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.__growth;

import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.motility._testing.RunTumbleMemory;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class _GrowthChemotaxis extends Model {
    public static void main(String[] args){
        Model.initialise(_GrowthChemotaxis.class);
    }

    public void build(){
        Constants.defineConstant("FLAGELLAR_FORCE_CONSTANT", 10.0);
        SimbioticsConfig.profiling = false;
         
        defineWorldSize(100, 20, 20);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0), new Brownian(0), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 70, 0));

        RunTumbleMemory chemotaxis = new RunTumbleMemory();
        chemotaxis.addSubstanceAttractant("oxygen");
        defineCellBehaviour(chemotaxis, "oxygen_chemotaxis");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "oxygen_chemotaxis"));
        defineChemicalInterface(new ChemicalSource(new double[]{100, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor");
        definePopulation("species_a", 10);
    }
}
