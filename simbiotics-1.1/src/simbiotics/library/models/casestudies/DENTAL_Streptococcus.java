/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.casestudies;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.NonSpecific;
import simbiotics.library.exporters.aggregation.NonSpecificAggregateSizeExporter;
import simbiotics.library.exporters.imaging.PopulationImageExporter;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.boundaries.CyclicalBoundary;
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
public class DENTAL_Streptococcus extends Model {
    public static void main(String[] args){
        initialise(DENTAL_Streptococcus.class);
    }

    public void build() {

        SimbioticsConfig.results_dir = "/home/jonny/desktop/dental_study/strep/";
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 75.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(182, 182, 182);

        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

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
        non_specific_b.spring_constant = 38;
        non_specific_b.range_factor = 3.0;
        defineCellBehaviour(non_specific_b, "non_specific_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("strep", new Color(70, 220, 15, 175), new Sphere(1.0), "non_specific_a"));
        defineCellSpecies(new CellSpecies("actino", new Color(216, 58, 58, 175), new Sphere(1.0), "non_specific_b"));

        defineExporter(new OD600Exporter(10.0), "od_data");
        defineExporter(new NonSpecificAggregateSizeExporter(10.0), "aggregate_size_nonspecific_data");
        defineExporter(new TimersExporter(10.0), "timers_data");
        defineExporter(new MSDExporter(10.0), "msd_data");
        defineExporter(new VACExporter(10.0), "vac_data");
        defineExporter(new VelocityExporter(10.0), "velocity_data");
        defineExporter(new PopulationImageExporter(600.0), "population_image");

        Sampler sample_exporter = new Sampler(10.0);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "sample_data");

        defineSchedule(new ExportPeriodically(10), "export_periodically");

        // define the cell populations
        definePopulation("strep", 10000);
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() >= 18000)
            Simbiotics.saveAndExit();
    }
}
