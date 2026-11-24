/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.performance_benchmarking;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Perf1_Planktonic3D extends Model {
    public static void main(String[] args){
        initialise(Perf1_Planktonic3D.class);
    }

    double world_size;
    int population;

    public void build(){

        initialConditions("1pL_1000");

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0)));

        // define the cell populations
        definePopulation("species_a", population);
    }

    public void initialConditions(String type){
        switch(type){
            case "1pL_10000":
                world_size = 10;
                population = 10000;
                break;
            case "1pL_1000":
                world_size = 10;
                population = 1000;
                break;
            case "1pL_100":
                world_size = 10;
                population = 100;
                break;

            case "10pL_10000":
                world_size = 21.54;
                population = 10000;
                break;
            case "10pL_1000":
                world_size = 21.54;
                population = 1000;
                break;
            case "10pL_100":
                world_size = 21.54;
                population = 100;
                break;

            case "100pL_10000":
                world_size = 46.15;
                population = 10000;
                break;
            case "100pL_1000":
                world_size = 46.15;
                population = 1000;
                break;
            case "100pL_100":
                world_size = 46.15;
                population = 100;
                break;

            case "1nL_100000":
                world_size = 10000;
                population = 100000;
                break;
            case "1nL_10000":
                world_size = 10000;
                population = 10000;
                break;
            case "1nL_1000":
                world_size = 10000;
                population = 1000;
                break;
            case "1nL_100":
                world_size = 10000;
                population = 100;
                break;

            // 1mL
            case "1mL_1000000":
                world_size = 10000;
                population = 1000000;
                break;
            case "1mL_100000":
                world_size = 10000;
                population = 100000;
                break;
            case "1mL_10000":
                world_size = 10000;
                population = 10000;
                break;
            case "1mL_1000":
                world_size = 10000;
                population = 1000;
                break;
            case "1mL_100":
                world_size = 10000;
                population = 100;
                break;
        }
    }
}
