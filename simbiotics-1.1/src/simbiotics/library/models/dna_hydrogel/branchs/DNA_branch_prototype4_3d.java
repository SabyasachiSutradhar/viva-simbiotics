/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.dna_hydrogel.branchs;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class DNA_branch_prototype4_3d extends Model {
    public static void main(String[] args){
        initialise(DNA_branch_prototype4_3d.class);
    }

    double world_x = 50;
    double world_y = 50;
    double world_z = 50;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 10.0);
        Constants.defineConstant("SPACE_BETWEEN_CELLS", 5.0);

        SimbioticsConfig.verlet_update = 10;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsComplete(), new AngularBonds(1.5), new Brownian(0.25), new Interactions(), new Friction(1)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());


        // MOLECULE STRUCTURE
        BranchingMorphology molecule_geometry = new BranchingMorphology();
        Sphere sphere = new Sphere(1.0, Color.RED);
        molecule_geometry.addGeometry(sphere, new Position(0.0, 0.0, 0.0), true);

        molecule_geometry.addGeometry(sphere, new Position(1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 1.0), new Position(0.0, 0.0, 0.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -1.0), new Position(0.0, 0.0, 0.0));

        molecule_geometry.addGeometry(sphere, new Position(2.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-2.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 2.0), new Position(0.0, 0.0, 1.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -2.0), new Position(0.0, 0.0, -1.0));

        molecule_geometry.addGeometry(sphere, new Position(3.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-3.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 3.0), new Position(0.0, 0.0, 1.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -3.0), new Position(0.0, 0.0, -1.0));

        molecule_geometry.addGeometry(sphere, new Position(4.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-4.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 4.0), new Position(0.0, 0.0, 1.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -4.0), new Position(0.0, 0.0, -1.0));

        molecule_geometry.addGeometry(sphere, new Position(5.0, 0.0, 0.2), new Position(1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-5.0, 0.0, 0.2), new Position(-1.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 5.0), new Position(0.0, 0.0, 1.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -5.0), new Position(0.0, 0.0, -1.0));

        molecule_geometry.addGeometry(sphere, new Position(6.0, 0.0, 0.2), new Position(5.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-6.0, 0.0, 0.2), new Position(-5.0, 0.0, 0.2));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, 6.0), new Position(0.0, 0.0, 5.0));
        molecule_geometry.addGeometry(sphere, new Position(-0.0, 0.0, -6.0), new Position(0.0, 0.0, -5.0));

        // ADHESION
        defineBindingSite(new BindingSite("e"));
        defineInteraction(new SpecificInteraction("e", new Pair("e", "e"), new SpringMechanism(40, 100)));
        defineCellBehaviour(new CellAdhesion("e"), "adhesion", "adhesion_e");


        ///// SPECIES /////
        defineCellSpecies(new CellSpecies("branch", new Color(103, 150, 220, 255), molecule_geometry, "adhesion_e"));
        defineCellSpecies(new CellSpecies("e", new Color(104, 147, 220, 255), molecule_geometry, "adhesion_e"));

        definePopulation("e", 30);
        //definePopulationInCircleNoOverlaps(new Pair("e", 50), new Pair(100.0, new Double[]{0.0, 0.0, 0.0}), 20);

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
        }
    }


}
