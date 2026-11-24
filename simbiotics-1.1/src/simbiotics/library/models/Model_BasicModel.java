package simbiotics.library.models;

import simbiotics.core.model.Model;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_BasicModel extends Model {
    public static void main(String[] args){
        initialise(Model_BasicModel.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 40, 100);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Collisions(), new Friction(2.0), new Gravity(0.2)));
        defineCollisions(new StandardCollisions());

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(0));

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere"));

        // define the initial cell populations
        //defineInitialCondition(new InitialPopulationFromImage("species_a", "results/geometry_image.csv"), "initial_population_image");
        defineInitialCondition(new InitialPopulation("species_a", 100), "initial_population");

        // define a povray exporter
        defineSchedule(new ExportPeriodically(10.0), "export_periodically");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("my_simbiotics/models/basic_model.json");
        }
    }
}
