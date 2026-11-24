/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.casestudies.gro;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.death.PressureDeath;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulationInArea;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class gro_Cooperation extends Model {
    public static void main(String[] args){
        initialise(gro_Cooperation.class);
    }

    public static double world_x = 300;
    public static double world_y = 25;
    public static double world_z = 300;
    public static double friction_constant = 1.25;
    public static double growth_rate = 0.1;
    public static double time_step = 0.025;
    public static double length = 1.0;
    public static double sample_time = 1.0;
    public static double image_time = 25.0;
    public static double diffusion_rate = 0.002;
    public static double degradation_rate = 20;
    public static double flux_rate = 1.0;
    public static int node_depth = 7;
    public static int initial_population = 200;
    public static double end_time = 3000;
    public static double max_pressure = 100;

    public static double
            max_rate = 0.0075,
            half_saturation = 1,
            maintenance = 0.00001,
            consumption_rate = 0.14,
            max_production_rate = 0.15;

    public void build(){

        SimbioticsConfig.partition_depth = 1;

        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 20.0);
        Constants.defineConstant("DIVISION_OFFSET", 0.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(length * 7), new Interactions(), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(node_depth));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        defineChemicalSpecies(new Chemical("A", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("B", diffusion_rate, degradation_rate));

        // CELL BODY
        double radius = 0.5;
        defineMorphology(new BacillusMorphology(length, radius), "rod");

        double base_production_rate = max_production_rate / 10;
        gro_CooperationGRN growth = new gro_CooperationGRN("A", "B", max_rate, half_saturation, maintenance, consumption_rate, max_production_rate, base_production_rate);
        defineCellBehaviour(growth, "growth");
        gro_CooperationGRN growth2 = new gro_CooperationGRN("B", "A", max_rate, half_saturation, maintenance, consumption_rate, max_production_rate, base_production_rate);
        defineCellBehaviour(growth2, "growth2");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new PressureDeath(max_pressure), "pressure_death");

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("A", flux_rate, false, false, true));
        membrane.membrane_fluxes.add(new MembraneFlux("B", -flux_rate, false, false, true));
        defineCellBehaviour(membrane, "membrane");
        Membrane membrane2 = new Membrane();
        membrane2.membrane_fluxes.add(new MembraneFlux("B", flux_rate, false, false, true));
        membrane2.membrane_fluxes.add(new MembraneFlux("A", -flux_rate, false, false, true));
        defineCellBehaviour(membrane2, "membrane2");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(132, 141, 220, 255), "rod", "membrane", "growth", "mitosis"));
        defineCellSpecies(new CellSpecies("rod_species2", new Color(220, 216, 146, 255), "rod", "membrane2", "growth2", "mitosis"));

        defineInitialCondition(new InitialPopulationInArea("rod_species", initial_population, Maths.generateEmpty3DVector(), new double[]{world_x/2, world_y/2, world_z/2}), "initial1");
        defineInitialCondition(new InitialPopulationInArea("rod_species2", initial_population, Maths.generateEmpty3DVector(), new double[]{world_x/2, world_y/2, world_z/2}), "initial2");

        defineExporter(new GeometryImageExporter(image_time), "geometry_image");
        defineSchedule(new ExportPeriodically(sample_time));

        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new WorldTime(), "time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("rod_species"), "rod_species");
        sampler.addSample(new CellNumber("rod_species2"), "rod_species2");
        sampler.addSample(new TotalIntracellularChemicalQuantity("A"), "A_intra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("A"), "A_extra");
        sampler.addSample(new TotalChemicalQuantity("A"), "A_total");
        sampler.addSample(new TotalIntracellularChemicalQuantity("B"), "B_intra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("B"), "B_extra");
        sampler.addSample(new TotalChemicalQuantity("B"), "B_total");
        defineExporter(sampler, "sampler");
        defineExporter(new GeometryImageExporter(image_time), "geometry_image");
        // CAMERA
      /*  Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
            /*try{
                ParameterTemplateGenerator.writeParameterTemplate(this);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }*/
        }

        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
