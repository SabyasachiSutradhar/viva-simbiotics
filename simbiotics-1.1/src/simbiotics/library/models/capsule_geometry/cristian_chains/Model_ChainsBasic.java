/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.core.model.World;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_ChainsBasic extends Model {
    public static void main(String[] args){
        initialise(Model_ChainsBasic.class);
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.01);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 40, 100);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new AngularBonds(), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.0)));

        defineCellAtPosition("species_a", new double[]{-1.0, 0.0, 0.1}, "i");
        defineCellAtPosition("species_b", new double[]{0.0, 0.0, 0.0}, "i1");
        defineCellAtPosition("species_a", new double[]{1.0, 0.0, 0.1}, "i2");


        // define the cell populations

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){

            Geometry i = getCell("i").getGeometry();
            Geometry i1 = getCell("i1").getGeometry();
            Geometry i2 = getCell("i2").getGeometry();

            i1.setAgent(i.getAgent());
            i2.setAgent(i.getAgent());

            PhysicalBond bond_i_i1 = new PhysicalBond(i, i1, new SpringMechanism(5));
            i.addPhysicalBond(bond_i_i1);
            i1.addPhysicalBond(bond_i_i1);

            PhysicalBond bond_i1_i2 = new PhysicalBond(i1, i2, new SpringMechanism(5));
            i1.addPhysicalBond(bond_i1_i2);
            i2.addPhysicalBond(bond_i1_i2);

            World.pause(2500);
        }

    }

}
