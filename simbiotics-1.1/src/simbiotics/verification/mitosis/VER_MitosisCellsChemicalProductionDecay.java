package simbiotics.verification.mitosis;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.grn.examples.ReactionGRN;
import simbiotics.library.behaviour.grn.examples.SynthesizingGRN;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.visualisation.graphics.drawers.IntracellularChemicalDrawer;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class VER_MitosisCellsChemicalProductionDecay extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_MitosisCellsChemicalProductionDecay.class);
        initialise(VER_MitosisCellsChemicalProductionDecay.class);
    }

    public static double world_size = 100;
    public static double brownian_constant = 1.0;
    public static double friction_constant = 1.0;
    public static double radius = 0.5;
    public static int initial_population = 1;
    public static double sample_time = 0.01;
    public static double end_time = 200;
    public static double growth_rate = 0.02;
    public static double growth_deviation = 0.0;

    public void build(){

        SimbioticsConfig.results_dir = "verification/results/VER_MitosisCellsChemicalProductionDecay/";
        defineConstant("DIVISION_OFFSET", 0.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Brownian(brownian_constant), new Friction(friction_constant)));
        defineCollisions(new StandardCollisions());

        defineChemicalSpecies(new Chemical("A"));

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(0));

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(radius), "sphere");

        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new ConstantGrowth(growth_rate, growth_deviation), "growth");
        SynthesizingGRN grn = new SynthesizingGRN("A");
        grn.velocity_constant = 1.0;
        defineCellBehaviour(grn, "production");
        defineCellBehaviour(new ReactionGRN("A", "", 10), "decay");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "growth", "production", "decay", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define the initial cell populations
        defineInitialCondition(new InitialPopulation("species_a", initial_population), "initial_population_image");
       // defineInitialCondition(new InitialIntracellularChemicalQuantity("species_a", "A", 100), "initial_chemical");

        // define data sampling
        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new MSD(), "msd");
        sampler.addSample(new VAC(), "vac");
        sampler.addSample(new TotalVelocity(), "total_vel");
        sampler.addSample(new AverageVelocity(), "avg_vel");
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new CellNumber("species_a"), "species_a");
        sampler.addSample(new TotalIntracellularChemicalQuantity("A"), "A_tot");
        sampler.addSample(new AverageIntracellularQuantity("A"), "A_avg");
        sampler.addSample(new TotalBiomass("species_a"), "species_a_biomass");
        defineExporter(sampler, "data");
        defineSchedule(new ExportPeriodically(sample_time), "save_data");
        defineDrawer(new IntracellularChemicalDrawer("A"));
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
