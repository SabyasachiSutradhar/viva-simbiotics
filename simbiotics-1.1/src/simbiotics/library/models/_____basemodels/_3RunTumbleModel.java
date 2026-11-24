/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models._____basemodels;

import simbiotics.core.model.Model;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class _3RunTumbleModel extends Model {
    public static void main(String[] args){
        initialise(_3RunTumbleModel.class);
    }

    public void build(){
        defineWorldSize(40, 40, 40);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(1), new Brownian(1), new Friction(2)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());
        defineCellBehaviour(new RunTumbleProportionalNeighbours(0.2, 0.3), "run_tumble");
        defineCellBehaviour(new RunTumbleProportionalNeighbours(0.15, 0.35), "run_tumble_2");
        defineCellSpecies(new CellSpecies("species_a", new Color(220, 127, 70, 175), new Sphere(0.8), "run_tumble"));
        defineCellSpecies(new CellSpecies("species_b", new Color(117, 216, 103, 145), new Sphere(1.1), "run_tumble_2"));
        definePopulation("species_a", 20);
        definePopulation("species_b", 10);
    }
}
