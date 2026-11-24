package simbiotics.examples.additionals;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.grn.examples.QuorumRepressilator;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExtracellularChemicalConcentration;
import simbiotics.library.exporters.sampler.samples.TotalCellularState;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialChemicalQuantityEverywhere;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model6a_Repressilator extends Model {

    public static void main(String[] args){
        initialise(Model6a_Repressilator.class);
    }

    public void build(){

        // define the world rules
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        // define chemicals
        defineChemicalSpecies(new Chemical("arabinose", 100, 0.1));

        // cell behaviours
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellBehaviour(new QuorumRepressilator("arabinose"), "gfp_expression");

        defineMorphology(new CoccusMorphology(), "sphere");

        // cell species
        defineCellSpecies(new CellSpecies("sender", Color.GREEN, new States(), "sphere", "run_tumble", "gfp_expression"));
        defineInitialCondition(new InitialPopulation("sender", 200));

        // inducer source
        //defineChemicalInterface(new ChemicalSource(new double[]{40.0, 40.0, 40.0}, new Flux("arabinose", 1)), "arabinose_source");
        defineInitialCondition(new InitialChemicalQuantityEverywhere("arabinose", 10), "initial_arabinose");
        Sampler sampler = new Sampler(1.0);
        sampler.addSample(new TotalCellularState("cI"), "cI");
        sampler.addSample(new TotalCellularState("tetR"), "tetR");
        sampler.addSample(new TotalCellularState("lacI"), "lacI");
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new TotalChemicalQuantity("arabinose"), "arabinose");
        sampler.addSample(new ExtracellularChemicalConcentration("arabinose"), "arabinose");
        defineExporter(sampler, "sampler");
        defineSchedule(new ExportPeriodically(1.0));
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("examples/models/6_ode_grn.json");
        }
    }
}
