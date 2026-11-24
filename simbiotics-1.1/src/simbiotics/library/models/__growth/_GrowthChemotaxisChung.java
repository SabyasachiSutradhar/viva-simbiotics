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
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.behaviour.motility.ChemotaxisFunction;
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
public class _GrowthChemotaxisChung extends Model {
    public static void main(String[] args){
        Model.initialise(_GrowthChemotaxisChung.class);
    }

    public void build(){
        Constants.defineConstant("FLAGELLAR_FORCE_CONSTANT", 10.0);
        SimbioticsConfig.profiling = false;
         
        defineWorldSize(40, 10, 10);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0), new Brownian(0), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 100, 2));

        Chemotaxis chemotaxis = new Chemotaxis("oxygen", 10, 70, 50);
        chemotaxis.setChemotaxisFunction(ChemotaxisFunction.SIGMOIDAL);
        defineCellBehaviour(chemotaxis, "oxygen_chemotaxis");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "oxygen_chemotaxis"));
        defineChemicalInterface(new ChemicalSource(new double[]{20, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor");
        //installCellAtPosition("species_a", new double[]{0.0, 0.0, 0.0});
        definePopulation("species_a", 100);
    }
}
