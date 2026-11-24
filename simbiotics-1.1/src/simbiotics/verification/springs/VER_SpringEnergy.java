package simbiotics.verification.springs;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class VER_SpringEnergy extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_SpringEnergy.class);
        initialise(VER_SpringEnergy.class);
    }

    public static double world_size = 100;
    public static double brownian_constant = 1.0;
    public static double friction_constant = 1.0;
    public static double radius = 0.5;
    public static int initial_population = 1000;
    public static double sample_time = 0.01;
    public static double end_time = 100;
    public static double spring_constant = 100;
    public static double spring_formation_rate = 100;

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(brownian_constant), new Friction(friction_constant)));
        defineCollisions(new StandardCollisions());

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(0));

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(radius), "sphere");

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(spring_constant, spring_formation_rate)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere", "aggregate_a"));

        // define the initial cell populations
        defineInitialCondition(new InitialPopulation("species_a", initial_population), "initial_population_image");

        // define data sampling
        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new MSD(), "msd");
        sampler.addSample(new VAC(), "vac");
        sampler.addSample(new TotalVelocity(), "total_vel");
        sampler.addSample(new AverageVelocity(), "avg_vel");
        sampler.addSample(new WorldTime(), "world_time");
        defineExporter(sampler, "data");
        defineSchedule(new ExportPeriodically(sample_time), "save_data");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
