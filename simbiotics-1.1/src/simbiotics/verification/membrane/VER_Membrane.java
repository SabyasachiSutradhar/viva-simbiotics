package simbiotics.verification.membrane;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialChemicalConcentrationEverywhere;
import simbiotics.library.initial_conditions.InitialChemicalQuantityEverywhere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.library.structures.MembraneFlux;

import java.awt.*;

/**
 * Created by jonny on 23/11/17.
 */
public class VER_Membrane extends Model {

    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_Membrane.class);
        initialise(VER_Membrane.class);
    }

    public static int grid_depth = 0;
    public static double radius = 0.5;
    public static double permeation_rate = 10;
    public static double sample_time = 0.01;
    public static double world_size = 10;
    public static double initial_concentration = 1e-15;
    public static double initial_quantity = 1000000;
    public static boolean concentration = false;
    public static boolean osmotic = false;
    public static boolean poisson = true;

    public void build(){

        // define the world rules
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(grid_depth));

        // define chemicals
        defineChemicalSpecies(new Chemical("arabinose", 0.1, 0.0));

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("arabinose", permeation_rate, osmotic, poisson));
        defineCellBehaviour(membrane, "membrane");

        // morphology
        defineMorphology(new CoccusMorphology(radius), "sphere");

        // cell species
        defineCellSpecies(new CellSpecies("sender", Color.GREEN, "sphere", "membrane"));
        definePopulation("sender", 1);

        if(concentration)
            defineInitialCondition(new InitialChemicalConcentrationEverywhere("arabinose", initial_concentration), "initial_concentration_everywhere");
        else
            defineInitialCondition(new InitialChemicalQuantityEverywhere("arabinose", initial_quantity), "initial_quantity_everywhere");

        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new TotalChemicalQuantity("arabinose"), "total_quantity");
        sampler.addSample(new TotalIntracellularChemicalQuantity("arabinose"), "intra_quantity");
        sampler.addSample(new TotalExtracellularChemicalQuantity("arabinose"), "extra_quantity");
        sampler.addSample(new ExtracellularChemicalConcentration("arabinose"), "extra_conc");
        sampler.addSample(new AverageIntracellularConcentration("arabinose"), "intra_conc");
        sampler.addSample(new WorldTime(), "world_time");
        defineExporter(sampler, "data");
        defineSchedule(new ExportPeriodically(sample_time), "");

    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > 100)
            Simbiotics.saveAndExit();
    }
}