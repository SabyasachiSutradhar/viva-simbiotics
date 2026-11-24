/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.casestudies;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.NonSpecific;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Dental_NonSpecific extends Model {
    public static void main(String[] args){
        initialise(Dental_NonSpecific.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(30, 30, 30);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        NonSpecific non_specific_a = new NonSpecific();
        non_specific_a.p_adhesion = 100;
        non_specific_a.spring_constant = 35;
        non_specific_a.range_factor = 3.0;
        defineCellBehaviour(non_specific_a, "non_specific_a");

        NonSpecific non_specific_b = new NonSpecific();
        non_specific_b.p_adhesion = 100;
        non_specific_b.spring_constant = 35;
        non_specific_b.range_factor = 3.0;
        defineCellBehaviour(non_specific_b, "non_specific_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "non_specific_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.5), "non_specific_b"));

        defineExporter(new OD600Exporter("/home/jonny/desktop/", 1.0), "od_exporter");

        // define the cell populations
        definePopulation("species_a", 1000);
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() >= 18000)
            Simbiotics.saveAndExit();
    }
}
