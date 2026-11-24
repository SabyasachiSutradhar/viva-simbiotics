package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNexp4j;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.DifferentialEquation;
import simbiotics.library.structures.MembraneFlux;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model13_DifferentialEquations extends Model {

    public static void main(String[] args){
        initialise(Model13_DifferentialEquations.class);
    }

    public void build(){

        // define the world rules
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));

        // define chemicals
        defineChemicalSpecies(new Chemical("arabinose", 100, 0.1));

        // cell behaviours
        DifferentialGRNexp4j grn = new DifferentialGRNexp4j();
        grn.species_list = "arabinose";
        grn.parameters = "k1 = 0.1";
        DifferentialEquation eq = new DifferentialEquation();
        eq.id = "arabinose";
        eq.equation = "k1";
        grn.equations.put("arabinose", eq);
        defineCellBehaviour(grn, "sender_genetics");


        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("arabinose", -1.0, false, true));
        defineCellBehaviour(membrane, "membrane");

        Chemotaxis chemotaxis = new Chemotaxis();
        chemotaxis.setChemoattractant("arabinose");
        defineCellBehaviour(chemotaxis, "chemotaxis");

        // morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // cell species
        defineCellSpecies(new CellSpecies("sender", Color.GREEN, "sphere", "sender_genetics", "membrane", "chemotaxis"));
        defineInitialCondition(new InitialPopulation("sender", 100));


        Sampler sampler = new Sampler(1.0);
        sampler.addSample(new WorldTime(), "time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new TotalChemicalQuantity("arabinose"), "total");
        sampler.addSample(new TotalExtracellularChemicalQuantity("arabinose"), "total_extra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("arabinose"), "total_intra");
        sampler.addSample(new AverageIntracellularQuantity("arabinose"), "avg_intra");
        defineExporter(sampler, "sample_data");

        defineSchedule(new ExportPeriodically(1.0));

    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
