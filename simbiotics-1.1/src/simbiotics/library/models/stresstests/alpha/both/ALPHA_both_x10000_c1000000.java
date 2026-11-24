/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.stresstests.alpha.both;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StaticField;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.model.Model;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class ALPHA_both_x10000_c1000000 extends Model {
    public static void main(String[] args){
        initialise(ALPHA_both_x10000_c1000000.class);
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.1);
        Constants.defineConstant("SPACE_BETWEEN_CELLS", 0.5);

        double x = 10000;
        int cells = 1000000;

        // create a world domain
        defineWorldSize(x, x, x);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StaticField(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(115, 156, 220, 175), new Sphere(1.0)));

        // define the cell population
        definePopulation("species_a", cells);

        Sampler sample_exporter = new Sampler(60);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "sample_data");
        defineSchedule(new ExportPeriodically(10), "export_periodically");

    }
}
