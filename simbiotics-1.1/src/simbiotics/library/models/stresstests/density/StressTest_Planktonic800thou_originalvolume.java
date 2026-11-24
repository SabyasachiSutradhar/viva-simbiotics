/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.stresstests.density;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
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
public class StressTest_Planktonic800thou_originalvolume extends Model {
    public static void main(String[] args){
        initialise(StressTest_Planktonic800thou_originalvolume.class);
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.1);
        Constants.defineConstant("SPACE_BETWEEN_CELLS", 0.5);

        // create a world domain
        defineWorldSize(1000, 1000, 1000);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StaticField(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(115, 156, 220, 175), new Sphere(1.0)));

        // define the cell population
        definePopulation("species_a", 800000);


        defineExporter(new TimersExporter(10), "timers_data");
        defineExporter(new MSDExporter(10), "msd_data");
        defineExporter(new VACExporter(10), "vac_data");
        defineExporter(new VelocityExporter(10), "velocity_data");

        Sampler sample_exporter = new Sampler(10);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "sample_data");
        defineSchedule(new ExportPeriodically(10), "export_periodically");

    }
}
