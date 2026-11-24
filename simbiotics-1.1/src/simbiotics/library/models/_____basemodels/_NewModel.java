/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models._____basemodels;

import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class _NewModel extends Model {
    public static void main(String[] args){
        initialise(_NewModel.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);

        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        definePhysics(new StandardPhysics(new Collisions(), new Gravity(1), new Friction(1), new Brownian(2)));
        defineDiffusion(new StandardDiffusion());
        defineCollisions(new StandardCollisions());

        defineCellSpecies(new CellSpecies("e coli", Color.RED, new Sphere(0.5)));
        definePopulation("e coli", 1000);
    }
}
