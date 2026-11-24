/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models._____basemodels;

import simbiotics.core.model.Model;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class _1BasicModel extends Model {
    public static void main(String[] args){
        initialise(_1BasicModel.class);
    }

    public void build(){
        defineWorldSize(40, 40, 40);
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(2)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(3)));
        definePopulation("species_a", 1000);
        definePopulation("species_b", 1000);
    }
}
