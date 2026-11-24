/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.visualisation.graphics.render;

import cx3dp.gui.XDir;
import cx3dp.gui.YDir;
import cx3dp.gui.ZDir;
import cx3dp.gui.physics.ShowNeighbors;
import cx3dp.gui.physics.ShowTimers;
import cx3dp.gui.simulation.OutD;
import cx3dp.gui.simulation.ShowObjectCount;
import cx3dp.gui.spacialOrganisation.DrawNodesToExchange;
import cx3dp.gui.spacialOrganisation.DrawSlotGrid;
import cx3dp.gui.spacialOrganisation.PartitionDrawerDistribution;
import cx3dp.gui.spacialOrganisation.WhatTheHellAreYouWaitingFor;
import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.parallelization.communication.Server;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.interfaces.iGUIFrame;
import simbiotics.core.scheduler.MultiThreadScheduler;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.visualisation.ui.ExternalWindow;
import simbiotics.visualisation.ui.KeyboardInterface;
import simbiotics.visualisation.ui.MouseInterface;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.models.dna_hydrogel.util.ScanHeight;
import simbiotics.library.executables.ExportPNGImage;
import simbiotics.library.executables.ExportPopulationImage;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class GUIFrame extends JFrame implements iGUIFrame {

    // gui panel (holds the canvas)
    private JPanel gui_panel;

    // gui canvas (renders the world)
    public GUICanvas canvas;

    // drawers and dialogs
    public ArrayList<Drawer> drawers_applied = new ArrayList<Drawer>();
    public ArrayList<ExternalWindow> dialogs = new ArrayList<ExternalWindow>();

    // frame menus
    private JMenu draweer_menu;
    private JMenu edit_menu;
    private JMenu options_menu;
    private JMenu perspective_menu;
    private JMenu recording_menu;
    private JMenu simbiotics_menu;
    private JMenu controls_menu;

    // text box
    private JTextField marking = new JTextField();


    ////////////////////////////////////////////////////////////////////
    /////////          Singleton pattern                       /////////
    ////////////////////////////////////////////////////////////////////

    public static GUIFrame current;
    public static GUIFrame getCurrent(){
        if(current == null)
            current = getStandardGUI();
        return current;
    }



    ////////////////////////////////////////////////////////////////////
    /////////           Constructors                           /////////
    ////////////////////////////////////////////////////////////////////

    public GUIFrame(){
        this(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
    }
    public GUIFrame(int width, int height){
        current = this;
        MultiThreadScheduler.addGUI(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        add(getMarking());
        init(width, height);
    }



    ////////////////////////////////////////////////////////////////////
    /////////           Rendering                              /////////
    ////////////////////////////////////////////////////////////////////

    public static BufferedImage takeScreenShot(Component component){
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        component.paintAll(image.getGraphics());
        return image;
    }

    public static void saveScreenShot(Component component, String file_name){
        BufferedImage image = takeScreenShot(component);
        try{
            ImageIO.write(image, "png", new File(file_name));
        }catch(IOException e){
            e.printStackTrace();
            System.out.println("GUIFrame.saveScreenShot() ! Error! Could not save a screenshot to ["+file_name+"]");
            System.err.println("GUIFrame.saveScreenShot() ! Error! Could not save a screenshot to ["+file_name+"]");
        }
        System.out.println("GUIFrame.saveScreenShot() ! Successfully taken screenshot ["+file_name+"]");
    }

    @Override
    public synchronized void paint(Graphics g){
        super.paint(g);
        try{
            for(ExternalWindow i : dialogs){
                if(i.isVisible()){
                    i.updateWindow();
                    i.repaint();
                }
            }
        }catch(Exception e){}
    }



    ////////////////////////////////////////////////////////////////////
    /////////      GUIFrame initialisation                     /////////
    ////////////////////////////////////////////////////////////////////

    /**
     * Initialise the gui frame
     *
     * @param width     the width of the frame view
     * @param height    the height of the frame view
     */
    public void init(int width, int height){

        // create the GUI panel
        add(createGUIPanel());

        // set the title and the size of the frame
        setTitle(Simbiotics.application_title+" "+Simbiotics.version);
        setSize(width, height);

        // set the location of the frame based on its server
        int y = 0;
        int x = 0;
        int serv = Server.getServer().getPort() - 2222;
        if(serv % 4 == 0){
            x = 0;
            y = 0;
        }else if(serv % 4 == 1){
            x = 0;
            y = height;
        }else if(serv % 4 == 2){
            x = width;
            y = 0;
        }else if(serv % 4 == 3){
            x = width;
            y = height;
        }
        this.setLocation(x, y);



        /** Create the menu bar and items **/

        // create the menu bar for the gui frame and add it
        JMenuBar menu_bar = new JMenuBar();
        setJMenuBar(menu_bar);

        // add the menus to the menu bar
        draweer_menu = new JMenu("Visualisation layers");
        edit_menu = new JMenu("Window");
        options_menu = new JMenu("Options");
        perspective_menu = new JMenu("View");
        recording_menu = new JMenu("Recording");
        simbiotics_menu = new JMenu("Functions");
        controls_menu = new JMenu("Controls");
        menu_bar.add(draweer_menu);
        menu_bar.add(simbiotics_menu);
        menu_bar.add(options_menu);
        menu_bar.add(perspective_menu);
        menu_bar.add(edit_menu);
        menu_bar.add(recording_menu);
        menu_bar.add(controls_menu);


        /** Create the menu item sub objects **/

        // create a pause button on the options menu
        JMenuItem pause = new JMenuItem("Pause");
        pause.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                ThreadHandler.togglePause();

            }
        });
        options_menu.add(pause);


        JMenuItem temp1 = new JMenuItem("Add complex worker thread");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                ThreadHandler.introduceNewComplexCommandWorker();
            }
        });
        options_menu.add(temp1);

        temp1 = new JMenuItem("Add simple worker thread");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                ThreadHandler.introduceNewSimpleCommandWorker();
            }
        });
        options_menu.add(temp1);



        //////////////////////////// PERSPECTIVE ////////////////////////////
        JMenuItem temp = new JMenuItem("Reset view");
        temp.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                canvas.resetView();
                canvas.getParent().repaint();

            }
        });
        perspective_menu.add(temp);
        temp = new JMenuItem("Side view");
        temp.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                canvas.showSide();
                canvas.getParent().repaint();

            }
        });


        perspective_menu.add(temp);
        temp = new JMenuItem("Top view");
        temp.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                canvas.showTop();
                canvas.getParent().repaint();
            }
        });

        perspective_menu.add(temp);

        temp = new JMenuItem("Optimize for Roi");
        temp.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                canvas.optimizeViewToRoi();
                canvas.getParent().repaint();
            }
        });
        //perspective_menu.add(temp);





        ////////////////////////////  SIMBIOTICS FUNCTIONS ////////////////////////////

        temp1 = new JMenuItem("Scan height");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                new ScanHeight().run();
            }
        });
        simbiotics_menu.add(temp1);


        ////////////////////////////  RECORDING  ////////////////////////////
        temp1 = new JMenuItem("Take snapshot (results/snapshots.png)");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                new ExportPNGImage().execute(null);
            }
        });
        recording_menu.add(temp1);

        temp1 = new JMenuItem("Take 3D scene image (results/geometry_image.csv)");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                new ExportPopulationImage().execute(null);
            }
        });
        recording_menu.add(temp1);

        temp1 = new JMenuItem("Start recording (results/video.av)");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                World world = World.getInstance();
                Camera camera = (Camera) world.getDevice("camera");
                if(camera != null){
                    if(camera.isActive()){
                        camera.stop();
                        world.removeDevice("camera");
                    }else{
                        camera.start();
                        return;
                    }
                }
                world.installDevice(camera = new Camera(SimbioticsConfig.results_dir + "results/video.avi", 10), "camera");
                camera.init(world.getModel());
                camera.start();
            }
        });
        recording_menu.add(temp1);


        temp1 = new JMenuItem("Stop recording");
        temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                World world = World.getInstance();
                Camera camera = (Camera) world.getDevice("camera");
                if(camera != null){
                    camera.stop();
                    world.removeDevice("camera");
                }
            }
        });
        recording_menu.add(temp1);

        //////////////////////////// CONTROLS ///////////////////////////

        temp1 = new JMenuItem("MOUSE");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("left click + drag = pan camera");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("right click + drag = rotate camera");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("mouse wheel = zoom");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("KEYBOARD");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("1 = pause");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("q = take snapshot (results/snapshot.png)");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("w = take 3D scene image (results/geometry_image.csv)");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("a = write exporters to file and finish recording");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("0 = exit");
        controls_menu.add(temp1);
        temp1 = new JMenuItem("space = change colour scheme");
        controls_menu.add(temp1);
        /*temp1.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                new ScanHeight().run();
            }
        });*/
    }


    /**
     * Create the standard GUIFrame
     *
     * @return the new GUI frame
     */
    public static GUIFrame getStandardGUI(){

        // create the gui frame
        GUIFrame gui_frame = new GUIFrame();

        // add drawers
        gui_frame.addDrawer(new XDir(), false);
        gui_frame.addDrawer(new YDir(), false);
        gui_frame.addDrawer(new ZDir(), false);
        gui_frame.addDrawer(new DrawLocalDiffusionNeighbours(), false);
        gui_frame.addDrawer(new DrawRemoteDiffusionNeighbours(), false);
        gui_frame.addDrawer(new OctreeDrawer(), false);
        gui_frame.addDrawer(new RemoteDiffusionNodeDrawer(), false);
        gui_frame.addDrawer(new NotRecivedDiffNode(), false);
        gui_frame.addDrawer(new PartitionNumberDrawer(), false);
        gui_frame.addDrawer(new ShowNeighbors(), true);
        gui_frame.addDrawer(new PartitionNeighbourDrawer(), false);
        gui_frame.addDrawer(new BoundariesDrawer(), true);
        gui_frame.addDrawer(new SphereSliceDrawer(), true);
        gui_frame.addDrawer(new NodeDrawer(), false);
        gui_frame.addDrawer(new ForceDrawer(), false);
        gui_frame.addDrawer(new InteractionDrawer(), false);
        gui_frame.addDrawer(new RemoteMarginDrawer(), false);
        gui_frame.addDrawer(new DrawNodesToExchange(), false);
        gui_frame.addDrawer(new RemotePartitionDrawer(), false);
        gui_frame.addDrawer(new DrawSlotGrid(), false);
        gui_frame.addDrawer(new PartitionDrawer(), false);
        gui_frame.addDrawer(new PartitionDrawerDistribution(), false);
        gui_frame.addDrawer(new RemoteMarginDrawer(), false);

        // add dialogs
        gui_frame.addDialog(new ShowObjectCount(), true);
        gui_frame.addDialog(new ShowTimers(), true);
        gui_frame.addDialog(OutD.current, true);//false
        gui_frame.addDialog(WhatTheHellAreYouWaitingFor.current, true);

        // return the new frame
        return gui_frame;
    }


    /**
     * Create the standard gui panel (to hold the canvas and listeners) and create the canvas
     *
     * @return the new GUI panel
     */
    public JPanel createGUIPanel(){
        if(gui_panel != null)
            return gui_panel;

        canvas = new GUICanvas();

        gui_panel = new JPanel();
        gui_panel.setBackground(Color.WHITE);
        gui_panel.setPreferredSize(new Dimension(800, 800));
        gui_panel.setVisible(true);
        gui_panel.setLayout(new BorderLayout());
        gui_panel.add(marking, BorderLayout.NORTH);
        gui_panel.add(canvas, BorderLayout.CENTER);

        MouseInterface m = new MouseInterface(canvas);
        gui_panel.addMouseMotionListener(m);
        gui_panel.addMouseListener(m);
        gui_panel.addMouseWheelListener(m);

        KeyboardInterface k = new KeyboardInterface();

        return gui_panel;
    }



    ////////////////////////////////////////////////////////////////////
    /////////               Drawers                            /////////
    ////////////////////////////////////////////////////////////////////

    public void addDrawer(final Drawer d){
        addDrawer(d, true);
    }
    public void addDrawer(final Drawer d, boolean show){
        final JMenuItem newAction = new JMenuItem(d.drawer_id);
        d.setCanvas(canvas);
        newAction.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent arg0){
                if(!drawers_applied.contains(d)){
                    drawers_applied.add(d);
                    d.added();
                    newAction.setText(d.drawer_id + " # ");
                }else{
                    drawers_applied.remove(d);
                    d.removed();
                    newAction.setText(d.drawer_id);
                }

                GUIFrame.this.repaint();
            }


        });
        if(show){
            drawers_applied.add(d);
            d.added();
            newAction.setText(d.drawer_id + " # ");
        }else{
            newAction.setText(d.drawer_id);
        }
        canvas.setDrawersApplied(drawers_applied);
        draweer_menu.add(newAction);
    }




    ////////////////////////////////////////////////////////////////////
    /////////               Dialogs                            /////////
    ////////////////////////////////////////////////////////////////////

    public void addDialog(final ExternalWindow ew){
        addDialog(ew, false);
    }

    public void addDialog(final ExternalWindow ew, boolean show){
        JMenuItem newAction = new JMenuItem(ew.name);
        newAction.addActionListener(new ActionListener() {

            public void actionPerformed(ActionEvent e){
                ew.setVisible(!ew.isVisible());
                if(ew.isVisible()){
                    dialogs.add(ew);

                    ew.addWindowListener(new WindowListener() {

                        public void windowOpened(WindowEvent arg0){
                        }

                        public void windowIconified(WindowEvent arg0){
                        }

                        public void windowDeiconified(WindowEvent arg0){
                        }

                        public void windowDeactivated(WindowEvent arg0){
                        }

                        public void windowClosing(WindowEvent arg0){
                            if(!arg0.getWindow().isVisible()){
                                dialogs.remove(ew);
                            }
                        }

                        public void windowClosed(WindowEvent arg0){
                        }

                        public void windowActivated(WindowEvent arg0){
                        }
                    });
                }else{
                    dialogs.remove(ew);
                }
            }
        });
        if(show){
            ew.setVisible(show);
            dialogs.add(ew);
        }
        edit_menu.add(newAction);
    }

    public void arrangeDialogsOnScreen(){
        int i = this.getX();
        for(ExternalWindow k : dialogs){
            k.arrangeWindow(i + this.getWidth(), this.getY());
            i += 250;
        }
    }



    ////////////////////////////////////////////////////////////////////
    /////////           Getters n setters                      /////////
    ////////////////////////////////////////////////////////////////////

    private String getDateTime(){
        DateFormat dateFormat = new SimpleDateFormat("yyyy.MM.dd.HH.mm.ss");
        Date date = new Date();
        return dateFormat.format(date);
    }

    public JTextField getMarking(){
        marking.setPreferredSize(new Dimension(100, 20));
        marking.setVisible(false);
        return marking;
    }

    public void setViewingSize720p(){
        canvas.getParent().setPreferredSize(new Dimension(1280, 720));
        canvas.setViewingSize(1280, 720);
        this.setBounds(0, 0, 1280, 720 + 40);
    }

    public void setViewingSize1080p(){
        canvas.getParent().setPreferredSize(new Dimension(1920, 1080));
        canvas.setViewingSize(1920, 1080);
        this.setBounds(0, 0, 1920, 1080 + 40);
    }

    public void setViewingSizePal(){
        canvas.getParent().setPreferredSize(new Dimension(640, 480));
        canvas.setViewingSize(640, 480);
        this.setBounds(0, 0, 640, 480 + 40);
    }

    public Rectangle getDrawingDimension(){
        return canvas.getBounds();
    }
}