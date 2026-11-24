package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialCellPosition;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model8_Colony extends Model {
    public static void main(String[] args){
        initialise(Model8_Colony.class);
    }

    public static double world_x = 1000;
    public static double world_y = 100;
    public static double world_z = 1000;
    public static boolean _3D = false;
    public static double friction_constant = 1.0;
    public static double gravity_constant= 1.0;
    public static double length = 1.0;
    public static double growth_rate = 0.02;
    public static double growth_deviation = 2.0;
    public static double sample_period = 25.0;

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(7), new Interactions(), new Gravity(gravity_constant), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        BacillusMorphology rod_body = new BacillusMorphology(length);
        defineMorphology(rod_body, "rod");

        // GROWTH
        ConstantGrowth growth = new ConstantGrowth(growth_rate, growth_deviation);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the cell species
        defineCellSpecies(new CellSpecies("rod_species", new Color(119, 140, 220, 255), "rod", "growth", "mitosis"));

        defineInitialCondition(new InitialCellPosition("rod_species", new double[]{1.0, -(world_y/2)+ 0.5, 1.0}), "initial_cell_position");

        Sampler sampler = new Sampler(sample_period);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "world_time");
        sampler.addSample(new CellNumber("rod_species"), "cells");
        defineExporter(sampler, "sample_data");
       // defineExporter(new GeometryImageExporter(sample_period), "geometry_image");
        defineSchedule(new ExportPeriodically(), "export_periodically");
       // defineExporter(new CellOrientationExporter(1.0), "cell_orientation");
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
