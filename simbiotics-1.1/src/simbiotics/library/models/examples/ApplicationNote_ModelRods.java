package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.membrane.Toxicity;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialChemicalConcentrationEverywhere;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.library.structures.MembraneFlux;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class ApplicationNote_ModelRods extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(ApplicationNote_ModelRods.class);
        initialise(ApplicationNote_ModelRods.class);
    }

    public static double world_size = 100;
    public static double radius = 0.5;
    public static int initial_population = 1;
    public static double sample_time = 0.01;
    public static double end_time = 60;

    public void build(){
        defineConstant("SPAWN_BOUNDARY_MARGIN", 10.0);

        defineWorldSize(world_size);
        definePhysics(new StandardPhysics(new CollisionsCapsular(), new Brownian(0.25), new Friction(5.0), new Interactions()));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(4));

        defineChemicalSpecies(new Chemical("S1", 100, 0));
        defineChemicalSpecies(new Chemical("S2", 10, 0));
        defineChemicalSpecies(new Chemical("S3", 10, 0));

        defineMorphology(new CoccusMorphology(1.0), "coccus");
        defineMorphology(new BacillusMorphology(1.5), "bacillus");
        defineCellBehaviour(new SBMLModule("/home/jonny/university/application_note/model/reaction1.xml", 1, 0.1), "sbml_1");
        defineCellBehaviour(new SBMLModule("/home/jonny/university/application_note/model/reaction2.xml", 1, 0.1), "sbml_2");

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("S1", 1000.0, false, false));
        membrane.membrane_fluxes.add(new MembraneFlux("S2", -1000.0, false, false));
        Membrane membrane2 = new Membrane();
        membrane2.membrane_fluxes.add(new MembraneFlux("S2", 100.0, false, false));
        membrane2.membrane_fluxes.add(new MembraneFlux("S3", -5.0, false, false));
        defineCellBehaviour(membrane, "membrane_1");
        defineCellBehaviour(membrane2, "membrane_2");
        defineCellBehaviour(new Toxicity("S3", 1e-60), "S3_death");
        defineCellBehaviour(new ConstantGrowth(0.13, 0.5), "growth_1");
        defineCellBehaviour(new ConstantCapsularGrowth(0.2, 0.5), "growth_2");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellSpecies(new CellSpecies("species_1", new Color(200, 0, 0, 200), "coccus", "membrane_1", "sbml_1", "growth_1", "mitosis", "S3_death"));
        defineCellSpecies(new CellSpecies("species_2", new Color(0, 200, 0, 200), "bacillus", "membrane_2", "sbml_2", "growth_2", "mitosis"));

        defineInitialCondition(new InitialPopulation("species_1", 25), "initial_population_1");
        defineInitialCondition(new InitialPopulation("species_2", 100), "initial_population_2");
        defineInitialCondition(new InitialChemicalConcentrationEverywhere("S1", 1e-20), "initial_chemical");

        Sampler sampler = new Sampler(1);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("species_1"), "species_1");
        sampler.addSample(new CellNumber("species_2"), "species_2");
        sampler.addSample(new MSD(), "msd");
        sampler.addSample(new VAC(), "vac");
        sampler.addSample(new TotalChemicalQuantity("S1"), "S1");
        sampler.addSample(new TotalChemicalQuantity("S2"), "S2");
        sampler.addSample(new TotalChemicalQuantity("S3"), "S3");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S1"), "extra_S1");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S2"), "extra_S2");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S3"), "extra_S3");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "intra_S1");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "intra_S2");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S3"), "intra_S3");

        defineExporter(sampler, "sample_data");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            //for(iCell cell : World.getInstance().getCellList())
               // cell.getGeometry().setIntracellularQuantity("S1", 100);
            this.saveToJSON("/home/jonny/university/application_note/model/model.json");
        }

        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
