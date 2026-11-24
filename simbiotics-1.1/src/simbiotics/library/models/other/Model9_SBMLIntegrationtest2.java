package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.library.structures.ChemicalFlux;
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
public class Model9_SBMLIntegrationtest2 extends Model {

    public static void main(String[] args){
        initialise(Model9_SBMLIntegrationtest2.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("S1", 20, 0));
        defineChemicalSpecies(new Chemical("S2", 20, 0));
        defineChemicalSpecies(new Chemical("S3", 20, 0));
        defineChemicalSpecies(new Chemical("S4", 20, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "active", 1);
        membrane.addSubstanceTransport("S2", "active", -0.05);
        membrane.addSubstanceTransport("S3", "active", -0.1);
        membrane.addSubstanceTransport("S4", "active", -2.0);

        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("data/sbml/basic_reaction3.xml", 1, 0.1), "sbml");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, new Sphere(1.1), "run_tumble", "membrane", "sbml"));

        defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new ChemicalFlux("S1", 2)), "s1_source");
        definePopulation("cell", 1);

        Sampler sampler = new Sampler(1);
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

    }

    int i = 0;
    public void prestep(){
        //if(i++ == 0)
           // World.getInstance().setExtracellularConcentrationEverywhere("S1", 10);
    }
}
