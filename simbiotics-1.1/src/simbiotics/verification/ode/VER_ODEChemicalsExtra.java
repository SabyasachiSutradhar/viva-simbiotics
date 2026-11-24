package simbiotics.verification.ode;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.States;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalCellularState;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialChemicalQuantityEverywhere;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.library.structures.MembraneFlux;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class VER_ODEChemicalsExtra extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_ODEChemicalsExtra.class);
        initialise(VER_ODEChemicalsExtra.class);
    }

    public static double world_size = 10;
    public static double radius = 0.5;
    public static int initial_population = 1;
    public static double sample_time = 0.01;
    public static double end_time = 100;

    public void build(){
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        defineChemicalSpecies(new Chemical("S1", 200, 0));
        defineChemicalSpecies(new Chemical("S2", 200, 0));
        defineChemicalSpecies(new Chemical("S3", 200, 0));

        defineMorphology(new CoccusMorphology(radius), "sphere");
        VER_ODE_grn grn = new VER_ODE_grn();
        grn.use_extracellular_chemicals = true;
        defineCellBehaviour(grn, "grn");

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("S1", 5, false, false));
        defineCellBehaviour(membrane, "membrane");

        States states = new States();
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, states, "sphere", "grn", "membrane"));

        defineInitialCondition(new InitialPopulation("cell", initial_population), "initial_population");
        defineInitialCondition(new InitialChemicalQuantityEverywhere("S1", 100), "initial_S1");

        Sampler sampler = new Sampler(1);
        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S3"), "S3");
        sampler.addSample(new TotalCellularState("S1"), "S1_state");
        sampler.addSample(new TotalCellularState("S2"), "S2_state");
        sampler.addSample(new TotalCellularState("S3"), "S3_state");
        sampler.addSample(new WorldTime(), "world_time");

        defineExporter(sampler, "sample_data");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            for(iAgent cell : World.getInstance().getCellList()){
                //cell.getGeometry().setIntracellularQuantity("S1", 100);
            }
        }
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
