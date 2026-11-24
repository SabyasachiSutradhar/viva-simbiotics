package simbiotics.examples;

import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.initial_conditions.InitialChemicalQuantity;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model9_SBMLIntegration extends Model {

    public static void main(String[] args){
        initialise(Model9_SBMLIntegration.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));
        defineChemicalSpecies(new Chemical("S1", 200, 0));
        defineChemicalSpecies(new Chemical("S2", 200, 0));
        defineChemicalSpecies(new Chemical("S3", 200, 0));
        defineChemicalSpecies(new Chemical("S4", 200, 0));

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("S1", 1, false, true));
        membrane.membrane_fluxes.add(new MembraneFlux("S4", -1, false, true));

        defineMorphology(new CoccusMorphology(0.6), "sphere");

        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("examples/sbml/basic_reaction2.xml", 0.1, 0.025), "sbml");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, "sphere", "run_tumble", "membrane", "sbml"));

        defineInitialCondition(new InitialPopulation("cell", 100));
        defineInitialCondition(new InitialChemicalQuantity("S1", 1000, Maths.generateEmpty3DVector()));

        Sampler sampler = new Sampler(0.1);
        sampler.addSample(new WorldTime(), "time");
        sampler.addSample(new TotalChemicalQuantity("S1"), "S1");
        sampler.addSample(new TotalChemicalQuantity("S2"), "S2");
        sampler.addSample(new TotalChemicalQuantity("S3"), "S3");
        sampler.addSample(new TotalChemicalQuantity("S4"), "S4");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S1"), "S1_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S2"), "S2_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S3"), "S3_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S4"), "S4_extra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S3"), "S3_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S4"), "S4_intra");
        defineExporter(sampler, "sample_data");
        defineSchedule(new ExportPeriodically());


    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
