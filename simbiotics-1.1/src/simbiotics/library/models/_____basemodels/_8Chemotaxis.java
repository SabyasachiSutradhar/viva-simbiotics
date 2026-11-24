/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models._____basemodels;

import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.devices.chemicals.ChemicalFeld2DImager;
import simbiotics.library.devices.chemicals.SubstanceSheppardFieldFromSource;
import simbiotics.library.exporters.chemicals.ChemicalField2DImageExporter;
import simbiotics.library.exporters.chemicals.SubstanceSheppardFromSourceExporter;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class _8Chemotaxis extends Model {
    public static void main(String[] args){
        Model.initialise(_8Chemotaxis.class);
    }

    public void build(){
        SimbioticsConfig.profiling = false;

        defineConstant("FLAGELLAR_FORCE_CONSTANT", 10.0);
        defineWorldSize(40, 10, 10);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0), new Brownian(0), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 1, 0.1));

        Chemotaxis chemotaxis = new Chemotaxis();
        chemotaxis.interpolated = true;
        chemotaxis.setChemoattractant("oxygen");
        defineCellBehaviour(chemotaxis, "oxygen_chemotaxis");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "oxygen_chemotaxis"));
        defineChemicalInterface(new ChemicalSource(new double[]{20, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor");
        defineChemicalInterface(new ChemicalSource(new double[]{-19, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor2");
        //installCellAtPosition("species_a", new double[]{0.0, 0.0, 0.0});
        definePopulation("species_a", 1000);


        defineDevice(new ChemicalFeld2DImager(Axis.X, 1, Axis.Z, 1, 0), "sheppard");
        defineExporter(new ChemicalField2DImageExporter("/home/jonny/", "sheppard", "oxygen", 10), "sheppard_exporter");
        defineDevice(new SubstanceSheppardFieldFromSource("oxygen_secretor", Axis.X, 1, Axis.Z, 1), "sheppard_distance");
        defineExporter(new SubstanceSheppardFromSourceExporter("/home/jonny/", "sheppard_distance", "oxygen", 10), "sheppard_distance_exporter");
    }
}
