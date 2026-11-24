/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples.casestudies.gro;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.examples.casestudies.gro.modules.CompetitionGRN;
import simbiotics.library.behaviour.death.PressureDeath;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulationInArea;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.orientation.Axis;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Study_gro_Competition extends Model {
    public static void main(String[] args){
        initialise(Study_gro_Competition.class);
    }

    public static double world_x = 150;
    public static double world_y = 25;
    public static double world_z = 150;
    public static double friction_constant = 1.0;
    public static double growth_rate = 0.1;
    public static double time_step = 0.025;
    public static double length = 1.0;
    public static double sample_time = 1.0;
    public static double image_time = 10.0;
    public static double end_time = 2000;
    public static double diffusion_rate = 0.1;
    public static double degradation_rate = 10.0;
    public static double flux_rate = 10.0;
    public static int initial_population = 80;
    public static int grid_depth = 5;
    public static double max_pressure = 100;

    public static double
            max_rate = 0.1,
            half_saturation = 10,
            consumption_rate = 0.01,
            production_rate = 10,
            maintenance = 0.1;

    public void build(){

      //  SimbioticsConfig.partition_depth = 1;
        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 20.0);
        Constants.defineConstant("DIVISION_OFFSET", 0.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(length * 7), new Interactions(), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(grid_depth));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        defineChemicalSpecies(new Chemical("A", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("B", diffusion_rate, degradation_rate));

        // CELL BODY
        double radius = 0.5;
        defineMorphology(new BacillusMorphology(length, radius), "rod");

        CompetitionGRN growth = new CompetitionGRN("A", "B", max_rate, half_saturation, consumption_rate, production_rate, maintenance);
        defineCellBehaviour(growth, "growth");
        CompetitionGRN growth2 = new CompetitionGRN("B", "A", max_rate, half_saturation, consumption_rate, production_rate, maintenance);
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


    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            try{
                ParameterTemplateGenerator.writeParameterTemplate(this);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }

        if(World.getInstance().getWorldTime() > end_time){
            Simbiotics.saveAndExit();
        }
    }
}
