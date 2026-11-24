/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.performance_benchmarking;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Perf1_GrowthColony3D extends Model {
    public static void main(String[] args){
        initialise(Perf1_GrowthColony3D.class);
    }

    double world_x;
    double world_y;
    double world_z;
    double radius;

    public void build(){

        world_x = 500;
        world_y = 100;
        world_z = 500;
        radius = 1.0;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        //defineCellBehaviour(new ConstantGrowth(0.00035), "growth");
        defineCellBehaviour(new ConstantGrowth(0.023), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(radius), "growth", "mitosis"));

        // define the cell populations
        defineCellAtPosition("species_a", new double[]{0.0, -(world_y / 2) + (radius / 2), 0.0});

        // DATA COLLECTION
        Sampler sample_exporter = new Sampler("/home/jonny/desktop/", 1);
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new ExecutionTime(), "time");
        defineExporter(sample_exporter, "population_size");
    }
}
