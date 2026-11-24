/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.biofilm_height.HeightProfiler;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.xGridPressure;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.biofilm.height.HeightExporter;
import simbiotics.library.exporters.biofilm.height.HeightMapExporter;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StaticField;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class COLONY_GrowerModel extends Model {
    public static void main(String[] args){
        initialise(COLONY_GrowerModel.class);
    }

    double world_x = 300;
    double world_y = 30;
    double world_z = 300;

    boolean _3D = true;
    boolean _second_frame = false;
    boolean _rods = true;
    boolean _export_data = false;
    boolean _record = true;
    int camera_interval = 30;
    int camera_framerate = 50;
    int end_time = 10000;

    double gravity_constant = 0.4;
    double friction_constant = 10.0;
    double cell_diameter = 1.0;
    double cell_length = 1.0;
    double cell_growth_rate = 0.004;

    int pause_time = 0;

    int pressure_colour_factor = 10;


    public void build(){
        SimbioticsConfig.view_width = 1280;
        SimbioticsConfig.view_height = 1280;

        // VARIABLES

        SimbioticsConfig.results_dir = "/home/jonny/project/biofilm/results/colony_examples/rodss_height10/";
        SimbioticsConfig.gui = true;
        Constants.defineConstant("TIME_STEP", 0.05);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 20.0);

        if(_second_frame) {
            defineGUIFrameBuilder("pressure_gui", new iGUIBuilder() {
                public ArrayList<Drawer> drawers;
                public GUIFrame frame;

                public void buildGUI(Object renderer) {
                    frame = new GUIFrame();

                    // create default drawers
                    // gui.addDrawer(new ConcentrationDrawerNumbers("nitrogen"), true);
                    frame.addDrawer(new NodeDrawer(), true);
                    frame.addDrawer(new InteractionDrawer(), false);
                    frame.addDrawer(new BoundariesDrawer(), true);
                    frame.addDrawer(new PartitionDrawer(), false);
                    frame.addDrawer(new OctreeDrawer(), false);
                    frame.addDrawer(new AxisDrawer(World.getInstance().getMinBounds()[0]), false);
                    frame.addDrawer(new AgentDrawer("eps"), false);
                    frame.addDrawer(new BacteriaPressureDrawer("rod_species", pressure_colour_factor));
                    frame.addDrawer(new BacteriaPressureDrawer("sphere_species", pressure_colour_factor));

                    // create custom drawers
                    if (drawers != null)
                        for (Drawer drawer : drawers)
                            frame.addDrawer(drawer, true);

                    // set the GUI to be visible
                    frame.setVisible(true);
                    GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
                }

                public void installDrawer(Drawer drawer) {
                    if (drawers == null)
                        drawers = new ArrayList<Drawer>();
                    drawers.add(drawer);
                }

                @Override
                public GUIFrame getFrame() {
                    return frame;
                }
            });
        }


        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(
                _3D ? new StandardPhysics(_rods ? new CollisionsCapsular(cell_length * 7) : new Collisions(), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant))
                :  new StandardPhysics2D(new Pair(Axis.Y, 0.0), _rods ? new CollisionsCapsular(cell_length * 7) : new Collisions(), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant))
        );

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StaticField(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        BacillusMorphology rod_body = new BacillusMorphology();
        Sphere sphere = new Sphere(cell_diameter);
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{cell_length, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(cell_growth_rate, 2.0);
        defineCellBehaviour(growth, "growth");


        ConstantGrowth growth_sphere = new ConstantGrowth(cell_growth_rate/4);
        defineCellBehaviour(growth_sphere, "growth_sphere");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(119, 140, 220, 255), rod_body, "growth", "mitosis"));
        defineCellSpecies(new CellSpecies("sphere_species", new Color(220, 154, 140, 255), new Sphere(1.0), "growth_sphere", "mitosis"));

        // CELL POSITIONS
        defineCellAtPosition(_rods ? "rod_species" : "sphere_species", new double[]{0.0, -(world_y/2) + (cell_diameter/2), 0.0});

        // define the height measuring device
        HeightProfiler profiler = new HeightProfiler(1, 1);
        defineDevice(profiler, "height_profiler");


        // define the height exporters
        if(_export_data){
            defineExporter(new GeometryImageExporter(50), "geometry_image");
            defineExporter(new HeightExporter(1), "height_data");
            defineExporter(new HeightMapExporter(10), "height_map");


            GridSampler pressure_capturer = new GridSampler(50);
            iGridSample pressure = new xGridPressure();
            pressure_capturer.forceResolution(new double[]{10, 10, 10});
            pressure_capturer.setFrameAxis(Axis.Y);
            pressure_capturer.addSample(pressure);
            pressure_capturer.includeExporterName(false);
          //  defineExporter(pressure_capturer, "pressure");
        }

        if(_record){
            if(_second_frame) {
                Camera camera = new Camera(SimbioticsConfig.results_dir + "colony_pressure.avi", camera_interval);
                camera.setFrameRate(camera_framerate);
                camera.setFrameId("pressure_gui");
                defineDevice(camera, "camera");
            }


            Camera camera2 = new Camera(SimbioticsConfig.results_dir + "colony_normal.avi", camera_interval);
            camera2.setFrameRate(camera_framerate);
            camera2.setFrameId("standard_gui");
            defineDevice(camera2, "camera2");
        }
    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(pause_time);
        }

        if(World.getInstance().getWorldTime() >= end_time)
            Simbiotics.saveAndExit();
    }
}
