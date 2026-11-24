package simbiotics.library.models.basu;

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
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.MembraneFlux;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class BasuModel extends Model {

    public static void main(String[] args){
        initialise(BasuModel.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));
        defineChemicalSpecies(new Chemical("AHL", 200, 0));

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("AHL", 1, false, false));

        defineMorphology(new CoccusMorphology(0.6), "sphere");

        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("data/david/basu_simbiotics.xml", 0.01, 0.001), "sbml");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, "sphere", "run_tumble", "membrane", "sbml"));

        defineInitialCondition(new InitialPopulation("cell", 1));
       // defineInitialCondition(new InitialChemicalQuantity("AHL", 1000, Maths.generateEmpty3DVector()));

        Sampler sampler = new Sampler(0.01);
        sampler.addSample(new TotalChemicalQuantity("LacI"), "LacI");
        sampler.addSample(new TotalChemicalQuantity("lacI"), "lacI");
        sampler.addSample(new TotalChemicalQuantity("AHL"), "AHL");
        sampler.addSample(new TotalIntracellularChemicalQuantity("AHL"), "AHL_intra");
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
