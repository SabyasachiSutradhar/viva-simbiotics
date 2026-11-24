/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.live_graphs;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.exporters.aggregation.AggregateExporter;
import simbiotics.library.exporters.aggregation.AggregateSizeExporter;
import simbiotics.library.exporters.aggregation.NonSpecificAggregateSizeExporter;
import simbiotics.library.exporters.imaging.PopulationImageExporter;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.exporters.physical_dynamics.InteractionExporter;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.OpticalDensity;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.model.Model;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class LIVE_OD_data extends Model {
    public static void main(String[] args){
        initialise(LIVE_OD_data.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 90)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0), "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.5), "aggregate_b"));

        // define the cell populations
        definePopulation("species_a", 500);
        definePopulation("species_b", 500);

        defineExporter(new OD600Exporter(10), "od600_data");
        defineExporter(new NonSpecificAggregateSizeExporter(10), "aggregate_size_nonspecific_data");
        defineExporter(new TimersExporter(10), "timers_data");
        defineExporter(new MSDExporter(10), "msd_data");
        defineExporter(new VACExporter(10), "vac_data");
        defineExporter(new VelocityExporter(10), "velocity_data");
        defineExporter(new InteractionExporter(10), "bond_data");
        defineExporter(new AggregateSizeExporter(10), "aggregate_size_specific_data");
        defineExporter(new AggregateExporter(10), "aggregate_data");
        defineExporter(new PopulationImageExporter(600.0), "population_image");

        Sampler sample_exporter2 = new Sampler(10);
        sample_exporter2.addSample(new WorldTime(), "world_time");
        sample_exporter2.addSample(new OpticalDensity(), "od");
        defineExporter(sample_exporter2, "od_data");

        Sampler sample_exporter = new Sampler(10);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "computational_data");

        defineSchedule(new ExportPeriodically(10), "export_periodically");
    }
}
