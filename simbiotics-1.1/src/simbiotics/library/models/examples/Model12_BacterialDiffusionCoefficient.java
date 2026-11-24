/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.drawers.ChemicalDrawer;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model12_BacterialDiffusionCoefficient extends Model {
    public static void main(String[] args){
        initialise(Model12_BacterialDiffusionCoefficient.class);
    }

    public void build() {

        // define the world domain size to be 20x40x20 micrometers
        defineWorldSize(100, 100, 100);

        // define the world Z and X boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(3));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define two bacterial species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9)));

        // define a population of the bacteria
        definePopulation("species_a", 1000);

        // define the data exporter for the velocity autocorrelation data
        defineExporter(new VACExporter("../results/", 10), "vac_data");

        // define a drawer which visualises oxygen in the chemical field
        defineDrawer(new ChemicalDrawer("oxygen"));
    }
}
