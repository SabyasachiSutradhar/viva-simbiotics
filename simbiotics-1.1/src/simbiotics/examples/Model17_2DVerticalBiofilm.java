/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.initial_conditions.InitialCellPosition;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model17_2DVerticalBiofilm extends Model {
    public static void main(String[] args){
        initialise(Model17_2DVerticalBiofilm.class);
    }

    double world_x;
    double world_y;
    double world_z;
    double radius;

    public void build(){

        world_x = 100;
        world_y = 5.0;
        world_z = 100;
        radius = 1.0;

        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Friction(5)));

        //defineCellBehaviour(new ConstantGrowth(0.00035), "growth");
        defineCellBehaviour(new ConstantGrowth(0.003), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineMorphology(new CoccusMorphology(0.5), "coccus");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "coccus", "growth", "mitosis"));

        // define the cell populations
        generateCells(10);

        // DATA COLLECTION
        defineExporter(new GeometryImageExporter(100.0), "geometry_image");
        Sampler sample_exporter = new Sampler(1);
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new ExecutionTime(), "time");
        defineExporter(sample_exporter, "population_size");
    }

    public void generateCells(double number){
        for(int i = 0; i < number; i++){
            double z = -(world_z / 2) + radius;
            double x = (-(world_x / 2) + radius) + ((Math.random() * (world_x - (2 * radius))) );
            defineInitialCondition(new InitialCellPosition("species_a", new double[]{x, 0.0, z}), "initial_cell_" + i);
        }
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
