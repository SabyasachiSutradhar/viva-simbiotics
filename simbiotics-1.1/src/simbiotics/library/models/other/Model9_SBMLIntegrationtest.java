package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model9_SBMLIntegrationtest extends Model {

    public static void main(String[] args){
        initialise(Model9_SBMLIntegrationtest.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("S1", 200, 0));
        defineChemicalSpecies(new Chemical("S2", 200, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "active", 1);
        membrane.addSubstanceTransport("S2", "active", -1);

        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("data/sbml/empty_reaction.xml", 1, 0.1), "sbml");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, new Sphere(1.1), "run_tumble", "membrane", "sbml"));
     //   defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new Flux("S1", 500)), "s1_source");
        definePopulation("cell", 1);

        Sampler sampler = new Sampler(1);
        sampler.addSample(new TotalChemicalQuantity("S1"), "S1");
        sampler.addSample(new TotalChemicalQuantity("S2"), "S2");


        sampler.addSample(new TotalExtracellularChemicalQuantity("S1"), "S1_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S2"), "S2_extra");

        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2_intra");

        defineExporter(sampler, "sample_data");

    }

    int i = 0;
    public void prestep(){
        if(i++ == 0){
            this.saveToJSON("/home/jonny/project/biofilm/gui/9_sbml.json");
            World.getInstance().setExtracellularConcentrationEverywhere("S1", 10);
        }
    }

}
