/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.DLVO;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1_DLVO_population extends Model {
    public static void main(String[] args){
        initialise(Model1_DLVO_population.class);
    }

    public void build() {

        SimbioticsConfig.verlet_update = 20;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(30, 30, 30);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new DLVO(), new Friction(2), new Brownian(2.0), new Collisions()));
        //definePhysics(new StandardPhysics(new Collisions(), new DLVO(), new Gravity(0.1), new Brownian(1), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.5)));

        // define the cell populations
        //definePopulation("species_a", 50);
        //definePopulation("species_b", 50);

        defineExporter(new OD600Exporter("/home/jonny/desktop/", 1.0), "od_exporter_bro");
        definePopulation("species_a", 1000);
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            World.pause(3000);
        }
    }
}
