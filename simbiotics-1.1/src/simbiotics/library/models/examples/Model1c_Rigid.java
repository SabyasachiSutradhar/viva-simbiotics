/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.PhysicalBondsRigid;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;

import java.awt.*;

import static cx3dp.utilities.Matrix.randomNoise;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1c_Rigid extends Model {
    public static void main(String[] args){
        initialise(Model1c_Rigid.class);
    }

    public void build() {

        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Brownian(0.5), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.35, 0.25);
        run_tumble.setRunForce(1);
        defineCellBehaviour(run_tumble, "run_tumble");
        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.0)));

        // define the cell populations
        defineCellAtPosition("species_a", new double[]{0.0, 0.0, 0.1}, "i");
        defineCellAtPosition("species_b", new double[]{-1.0, 0.0, 0.0}, "j");
        defineCellAtPosition("species_a", new double[]{1.0, 0.0, 0.1}, "k");
    }

    int n = 0;
    double time_step_sqrt = Math.sqrt(Constants.get("TIME_STEP"));
    public void prestep(){
        if(n++ == 0){
            createBonds();
            World.pause(3000);
        }


       // Geometry k = getCell("k").getGeometry();
       // double[] random_force = randomNoise(0.1 / time_step_sqrt, 3);
       // k.applyForce(random_force);
    }

    public void createBonds(){
        Geometry i = getCell("i").getBody().getParentGeometry();
        Geometry j = getCell("j").getBody().getParentGeometry();
        Geometry k = getCell("k").getBody().getParentGeometry();

        PhysicalBond bond_ij = new PhysicalBond(i, j, new SpringMechanism(10));
        i.addPhysicalBond(bond_ij);
        j.addPhysicalBond(bond_ij);

        PhysicalBond bond_ik = new PhysicalBond(i, k, new SpringMechanism(10));
        i.addPhysicalBond(bond_ik);
        k.addPhysicalBond(bond_ik);
    }
}
