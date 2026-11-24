package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.engine.Library;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.model.Model;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model18_Chemotaxis extends Model {
    public static void main(String[] args){
        Model.initialise(Model18_Chemotaxis.class);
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
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "oxygen_chemotaxis"));
        defineDevice(new ChemicalSource(new double[]{20, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor");
        defineDevice(new ChemicalSource(new double[]{-19, 0, 0}, new ChemicalFlux("oxygen", 1000)), "oxygen_secretor2");
        defineInitialCondition(new InitialPopulation("species_a", 1000), "initial_a");


        //defineDevice(new ChemicalFeld2DImager(Axis.X, 1, Axis.Z, 1, 0), "sheppard");
        //defineExporter(new ChemicalField2DImageExporter("/home/jonny/", "sheppard", "oxygen", 10), "sheppard_exporter");
        //defineDevice(new SubstanceSheppardFieldFromSource("oxygen_secretor", Axis.X, 1, Axis.Z, 1), "sheppard_distance");
        //defineExporter(new SubstanceSheppardFromSourceExporter("/home/jonny/", "sheppard_distance", "oxygen", 10), "sheppard_distance_exporter");
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
