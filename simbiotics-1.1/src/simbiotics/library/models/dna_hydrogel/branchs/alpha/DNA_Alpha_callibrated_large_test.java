/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.dna_hydrogel.branchs.alpha;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.MSD;
import simbiotics.library.exporters.sampler.samples.VAC;
import simbiotics.library.exporters.sampler.samples.WorldTemperature;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models.dna_hydrogel.util.*;
import simbiotics.library.physics.forces.AngularBonds;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.temperature.TemperatureSweep;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;
import simbiotics.utils.tools.Units;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 14/07/15.
 */
public class DNA_Alpha_callibrated_large_test extends Model {
    public static void main(String[] args) throws IllegalAccessException {
        ParameterTemplateGenerator.writeParameterTemplate(DNA_Alpha_callibrated_large_test.class);
        initialise(DNA_Alpha_callibrated_large_test.class);
    }

    public static boolean export_data = true;

    public static boolean temperature_sweep = false;
    public static double temperature_sweep_rate = 0.0001;

    public static double world_size = 5.0;
    public static double arm_length = 2.0;
    public static double arm_radius = 1.0;
    public static int collisions_range = 4;

    public static double brownian_constant = 0.005;
    public static double angular_bond_constant = 0.5;
    public static double friction_constant = 1.0;

    public static double temperature = 35.0;

    public static int verlet_update = 10;

    public static double collision_constant = 50;
    public static double hybridisation_constant = 0.05;
    public static double hybridisation_rate = 100;

    public static double sample_image_period = 10;
    public static double sample_period = 1;

    public static double time_step = 0.01;
    public static double concentration = 0.002;

    public static double spring_offset = 0.05;
    public static double spring_extension = 0.4;

    public void build(){

        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", spring_offset);
        Constants.defineConstant("SPRING_EXTENSION", spring_extension);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", collision_constant);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 4.0);
        Constants.defineConstant("SPACE_BETWEEN_CELLS", 5.0);
        SimbioticsConfig.verlet_update = verlet_update;

        Units.setBaseLengthUnit("nm");
        Units.setBaseMassUnit("ng");
        Units.setBaseTimeUnit("ps");
        Units.setBaseTemperatureUnit("C");

        defineTemperature(temperature);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new DNA_CollisionsTemperatureDependent(collisions_range), new DNA_BrownianTemperatureDependent(brownian_constant), new AngularBonds(angular_bond_constant), new Interactions(), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());


        // MOLECULE STRUCTURE
        ChainedMorphology molecule_geometry = new ChainedMorphology();
        Sphere sphere = new Sphere(arm_radius * 2, Color.RED);
        molecule_geometry.addGeometry(sphere, new Position(0.0, 0.0, 0.0), true);
        molecule_geometry.addGeometry(sphere, new Position(arm_length, 0.0, 0.0), "tubular");

        // ADHESION
        defineBindingSite(new BindingSite("e"));
        defineInteraction(new SpecificInteraction("e_interaction", new Pair("e", "e"), new SpringMechanism(hybridisation_constant, hybridisation_rate)));
        DNAHybridisation adhesion = new DNAHybridisation("e");
        defineCellBehaviour(adhesion, "cell_adhesion");

        defineCellBehaviour(new CellularProperties(), "property_holder");

        ///// SPECIES /////
        defineCellSpecies(new CellSpecies("branch", new Color(103, 150, 220, 200), molecule_geometry));
        defineCellSpecies(new CellSpecies("e", new Color(70, 128, 220, 200), sphere, "cell_adhesion", "property_holder"));

        //defineCellAtPosition("branch", new double[]{0.0, 0.0, 0.0}, "c1");
        //definePopulationInCircleNoOverlaps(new Pair("branch", 200), new Pair(world_x/2 - (world_x/10), new Double[]{0.0, 0.0, 0.0}), 6);
        definePopulation("branch", (int)calculateNumberOfCells(concentration));
      //  generateCells(calculateNumberOfCells(0.002));

        if(export_data){
          //  TimeSeriesSampler sampler = new TimeSeriesSampler(sample_image_period);
          //  sampler.setEncoder(new DNAConnectivityEncoder());
          //  defineExporter(sampler, "connectivity");

            Sampler bonded = new Sampler(sample_period);
            bonded.addSample(new WorldTime());
            bonded.addSample(new WorldTemperature());
            bonded.addSample(new DNA_NumberOfBranchArms(), "strands");
            bonded.addSample(new DNA_NumberOfBranchArmsBonded(), "hybridised");
            bonded.addSample(new MSD());
            bonded.addSample(new VAC());
            defineExporter(bonded, "melting_temperature_data");

        }

        defineSchedule(new ExportPeriodically(sample_period, true), "export_periodically");

        if(temperature_sweep)
            defineSchedule(new TemperatureSweep(temperature_sweep_rate), "temperature");
    }

    public double calculateNumberOfCells(double concentration){
        double avocadros_constant = 6.02214086e23;
        double volume = World.getInstance().getWorldVolumeInLitres();
        return avocadros_constant * concentration * volume;
    }

    public void generateCells(double max_population){
        double limit = (world_size/2);
        double resolution_x = 5.3;
        double resolution_y = 5.1;
        double resolution_z = 5.1;
        double padding = 1.0;

        int n = 0;
        for(double x = (-limit + padding); x <= (limit - padding - resolution_x); x += resolution_x){
            for(double y = (-limit + padding); y <= (limit - padding - resolution_y); y += resolution_y){
                for(double z = (-limit + padding); z <= (limit - padding - resolution_z); z += resolution_z){
                        if(n >= max_population){
                            System.out.println("Spawned " + n + " strands");
                            return;
                        }
                    defineCellAtPosition("branch", new double[]{x, y, z});
                    n++;
                }
            }
        }
        System.out.println("Spawned " + n + " strands");
    }

    public Geometry getGeometryAtPosition(ArrayList<Geometry> geometries, double[] position){
        for(Geometry geometry : geometries)
            if(Maths.areEquivalent(geometry.getMassLocation(), position))
                return geometry;
        return null;
    }

    HashMap<Geometry, double[]> to_connect = new HashMap<>();
    HashMap<Geometry, iAgent> to_connect_to = new HashMap<>();

    public void addEs(iAgent cell){
        ArrayList<Geometry> full_body = cell.getFullBody();
        double[] position = cell.getPosition();

        ArrayList<Position> local_positions = new ArrayList<>();
        local_positions.add(new Position(2.0, 0.0, 0.0));

        ArrayList<Position> child_positions = new ArrayList<>();
        child_positions.add(new Position(3.0, 0.0, 0.0));

        for(int i = 0; i < local_positions.size(); i++){
            Position local_position = local_positions.get(i);
            double[] current_position = Maths.add(position, local_position);
            double[] child_position = Maths.add(position, child_positions.get(i));
            Geometry geometry = getGeometryAtPosition(full_body, current_position);

            to_connect.put(geometry, child_position);
            to_connect_to.put(geometry, cell);

        }
    }

    int x = 0;

    public void prestep(){
        if(x++ == 0){
            for(iAgent cell : World.getInstance().getCellList())
                addEs(cell);

            for(Map.Entry<Geometry, double[]> connection : to_connect.entrySet()){
                iAgent cell = World.getInstance().spawnCell("e", connection.getValue());
                Geometry geometry = connection.getKey();
                Geometry other_geometry = cell.getGeometry();

                PhysicalBond spring = new PhysicalBond(geometry, other_geometry, new SpringMechanism(150));
                spring.unbreakable = true;
                spring.bond_type = "internal_bond";
                spring.bond_geometry = "segmented";
                geometry.addPhysicalBond(spring);
                other_geometry.addPhysicalBond(spring);

                CellularProperties property_holder = cell.getCellModuleCasted("property_holder");
                property_holder.addProperty("branch_id", geometry);
            }
        }
    }
}
