/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.dna_hydrogel.branchs;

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
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.WorldTemperature;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models._ding.TimeSeriesSampler;
import simbiotics.library.models.dna_hydrogel.util.*;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.temperature.TemperatureSweep;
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
public class DNA_branch_prototype10_melting_3D extends Model {
    public static void main(String[] args){
        initialise(DNA_branch_prototype10_melting_3D.class);
    }

    double world_x = 100;
    double world_y = 100;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 5.0);
        Constants.defineConstant("SPACE_BETWEEN_CELLS", 5.0);
        SimbioticsConfig.verlet_update = 10;

        Units.setBaseLengthUnit("nm");
        Units.setBaseMassUnit("ng");
        Units.setBaseTimeUnit("us");
        Units.setBaseTemperatureUnit("C");

        defineTemperature(35.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new DNA_CollisionsTemperatureDependent(4), new DNA_BrownianTemperatureDependent(0.5), new Interactions(), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());


        // MOLECULE STRUCTURE
        BranchingMorphology molecule_geometry = new BranchingMorphology();
        Sphere sphere = new Sphere(1.0, Color.RED);
        molecule_geometry.addGeometry(sphere, new Position(0.0, 0.0, 0.0), true);
        molecule_geometry.addGeometry(sphere, new Position(2.0, 0.0, 0.0), new Position(0.0, 0.0, 0.0), "tubular");

        // ADHESION
        defineBindingSite(new BindingSite("e"));
        defineInteraction(new SpecificInteraction("e", new Pair("e", "e"), new SpringMechanism(100, 100)));
        CellAdhesion adhesion = new CellAdhesion("e");
        adhesion.max_cell_bonds = 1;
        adhesion.can_bond_to_self = false;
        defineCellBehaviour(adhesion, "cell_adhesion");

        defineCellBehaviour(new CellularProperties(), "property_holder");

        ///// SPECIES /////
        defineCellSpecies(new CellSpecies("branch", new Color(103, 150, 220, 200), molecule_geometry));
        defineCellSpecies(new CellSpecies("e", new Color(70, 128, 220, 200), sphere, "cell_adhesion", "property_holder"));

        //defineCellAtPosition("branch", new double[]{0.0, 0.0, 0.0}, "c1");
        //definePopulationInCircleNoOverlaps(new Pair("branch", 200), new Pair(world_x/2 - (world_x/10), new Double[]{0.0, 0.0, 0.0}), 6);
       // definePopulation("branch", 12044);
        generateCells();

        TimeSeriesSampler sampler = new TimeSeriesSampler(1.0);
        sampler.setEncoder(new DNAConnectivityEncoder());
        defineExporter(sampler, "connectivity");

        Sampler bonded = new Sampler(1);
        bonded.addSample(new WorldTime());
        bonded.addSample(new WorldTemperature());
        bonded.addSample(new DNA_NumberOfBranchArms());
        bonded.addSample(new DNA_NumberOfBranchArmsBonded());
        defineExporter(bonded, "bonded");

        defineDrawer(new DNACenterDrawer());

        defineSchedule(new TemperatureSweep(0.01), "temperature");
    }

    public void calculateNumberOfCells(double concentration){
        double avocadros_constant = 6.02214086e23;
        double volume = World.getInstance().getWorldVolumeInLitres();


                //200 * (6.02214086e23) × (5e−23)
    }

    public void generateCells(){
        double limit_x = (world_x/2);
        double limit_y = (world_y/2);
        double limit_z = (world_z/2);
        double resolution_x = 6.0;
        double resolution_y = 3.5;
        double resolution_z = 3.5;
        double padding = 1.0;

        boolean cap_population = true;
        //int max_population = 36132;
        int max_population = 12044;
        int n = 0;
        for(double x = (-limit_x + padding); x <= (limit_x - padding - resolution_x); x += resolution_x){
            for(double y = (-limit_y + padding); y <= (limit_y - padding - resolution_y); y += resolution_y){
                for(double z = (-limit_z + padding); z <= (limit_z - padding - resolution_z); z += resolution_z){
                    if(cap_population)
                        if(n++ >= max_population){
                            System.out.println("Spawned " + (n-1) + " strands");
                            return;
                        }
                    defineCellAtPosition("branch", new double[]{x, y, z});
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

                PhysicalBond spring = new PhysicalBond(geometry, other_geometry, new SpringMechanism(100));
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
