package simbiotics.library.models.casestudies.cellmodeller4;

import simbiotics.library.agents.Cell;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.ConcentrationDrawerNumbers;
import simbiotics.visualisation.graphics.drawers.StateDrawer;
import simbiotics.library.behaviour.grn.BoundaryDetectionGRNReceiver;
import simbiotics.library.behaviour.grn.BoundaryDetectionGRNSender;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class CM4_Edge extends Model {

    public static void main(String[] args){
        initialise(CM4_Edge.class);
    }

    public static double world_x = 150;
    public static double world_y = 50;
    public static double world_z = 100;
    public static double flux_rate = 1;
    public static double cell_length = 1;
    public static double growth_rate = 0.025;
    public static double growth_rate_deviation = 0.1;
    public static double diffusion_rate = 0.1;
    public static double degradation_rate = 0.01;
    public static double stop_growing_time = 750;
    public static double end_time = 1200;
    public static double sample_image_period = 10;
    public static int node_depth = 5;

    public void build(){

        defineConstant("DIVISION_OFFSET", 0.0);
        defineConstant("TIME_STEP", 0.025);

       // SimbioticsConfig.parallel = false;

        // define the world rules
        defineWorldSize(world_x, world_y, world_z);
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Interactions(), new Friction(2.0), new CollisionsCapsular(cell_length * 7)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(7), new Interactions(), new Gravity(2.0), new Friction(2.0)));

        //definePhysics(new StandardPhysics(new CollisionsCapsular(7), new Interactions(), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(node_depth));

        // define chemicals
        defineChemicalSpecies(new Chemical("AHL", diffusion_rate, degradation_rate));

        // cell behaviours
        defineCellBehaviour(new RunTumble(growth_rate, growth_rate_deviation), "run_tumble");
        BoundaryDetectionGRNSender sender_grn = new BoundaryDetectionGRNSender();
        sender_grn.active = true;
        defineCellBehaviour(sender_grn, "sender_grn");
        defineCellBehaviour(new BoundaryDetectionGRNReceiver(), "receiver_grn");

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("AHL", -flux_rate*10, false, false, true));
        defineCellBehaviour(membrane, "sender_membrane");

        Membrane membrane2 = new Membrane();
        membrane2.membrane_fluxes.add(new MembraneFlux("AHL", flux_rate*2, false, false, true));
        defineCellBehaviour(membrane2, "receiver_membrane");

        defineMorphology(new CoccusMorphology(), "sphere");

        // CELL BODY
        double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        BacillusMorphology rod_body = new BacillusMorphology(cell_length);
        //rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        //rod_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // GROWTH
        ConstantGrowth growth = new ConstantGrowth(growth_rate);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("sender", new Color(0, 0, 0, 255), rod_body, "growth", "mitosis", "sender_grn", "sender_membrane"));
        defineCellSpecies(new CellSpecies("receiver", new Color(0, 0, 0, 255), rod_body, "growth", "mitosis", "receiver_grn" ,"receiver_membrane"));

        // CELL POSITIONS
        defineCellAtPosition("sender", new double[]{-10.0, -(world_y/2) + diameter, 0.0});
        defineCellAtPosition("receiver", new double[]{10.0, -(world_y/2) + diameter, 0.0});

        // cell species
       // defineCellSpecies(new CellSpecies("sender", Color.BLACK, new States(), "sphere", "sender_grn", "sender_membrane", "run_tumble"));
       // defineCellSpecies(new CellSpecies("receiver", Color.BLACK, new States(), "sphere", "receiver_grn", "receiver_membrane", "run_tumble"));


        //defineInitialCondition(new InitialPopulation("sender", 250));
        //defineInitialCondition(new InitialPopulationFromImage("receiver", "results/geometry_image.csv", true), "image");

        // inducer source
        //defineChemicalInterface(new ChemicalSource(new double[]{40.0, 40.0, 40.0}, new Flux("arabinose", 1)), "arabinose_source");
       // defineInitialCondition(new InitialChemicalQuantityEverywhere("arabinose", 10), "initial_arabinose");

        Sampler sampler = new Sampler(1.0);
        sampler.addSample(new TotalCellularState("AHL"), "AHL");
        sampler.addSample(new TotalCellularState("AiiA"), "AiiA");
        sampler.addSample(new TotalCellularState("LuxI"), "LuxI");
        sampler.addSample(new TotalCellularState("CFP"), "CFP");
        sampler.addSample(new TotalCellularState("YFP"), "YFP");
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new TotalChemicalQuantity("AHL"), "total_AHL");
        sampler.addSample(new TotalExtracellularChemicalQuantity("AHL"), "extra_AHL");
        sampler.addSample(new ExtracellularChemicalConcentration("AHL"), "extra_AHL_conc");
        sampler.addSample(new TotalIntracellularChemicalQuantity("AHL"), "intra_AHL");
        defineExporter(sampler, "sampler");
        defineExporter(new GeometryImageExporter(sample_image_period), "geometry_image");
        defineSchedule(new ExportPeriodically(1.0));

        defineDrawer(new StateDrawer("AHL"), false);
        defineDrawer(new StateDrawer("YFP"), false);
        defineDrawer(new ConcentrationDrawerNumbers("AHL"), false);
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("examples/models/6_ode_grn.json");
            try{
                ParameterTemplateGenerator.writeParameterTemplate(this);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }

        if(World.getInstance().getWorldTime() > stop_growing_time){
            for(iAgent cell : World.getInstance().getCellList()){
                ((Cell) cell).removeCellModule("growth");
                if(cell.getAgentType().equals("sender"))
                    cell.getCellModule("sender_grn").setActive(true);
                   // ((Cell) cell).installCellBehaviour("sender_grn", World.getInstance().getCellBehaviour("sender_grn").getCopy());
            }
            //SolverManager.setSolverActive("physics", false);
        }

        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
