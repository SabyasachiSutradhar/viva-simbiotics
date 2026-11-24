package simbiotics.visualisation.ui;

import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.plugs.interfaces.iGUIFrame;
import simbiotics.visualisation.graphics.render.GUIFrame;

import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 15/07/17.
 */
public class GUIManager {

    public static void loadDefault(){
        getInstance().installFrameBuilder("standard_gui", new StandardGUIBuilder());
    }

    ////////////////////////////////////////////
    /////////    Singleton pattern      ////////
    ////////////////////////////////////////////

    private static GUIManager instance;

    public static GUIManager getInstance(){
        if(instance == null)
            instance = new GUIManager();
        return instance;
    }


    ////////////////////////////////////////////
    /////////     GUIManager            ////////
    ////////////////////////////////////////////

    public HashMap<String, iGUIFrame> frames;
    public HashMap<String, iGUIBuilder> frame_builders;
    public StandardGUIBuilder gui;

    public GUIManager(){

    }

    public void build(){
        if(frame_builders == null){
            iGUIBuilder builder = new StandardGUIBuilder();
            installFrameBuilder("standard_gui_builder", builder);
            builder.buildGUI(this);
            return;
        }

        for(Map.Entry<String, iGUIBuilder> builder : frame_builders.entrySet())
            builder.getValue().buildGUI(this);
    }

    public void installFrameBuilder(String frame_id, iGUIBuilder builder){
        if(frame_builders == null)
            frame_builders = new HashMap<>();
        frame_builders.put(frame_id, builder);
    }

    public void installFrame(String frame_id, iGUIFrame frame){
        if(frames == null)
            frames = new HashMap<>();
        frames.put(frame_id, frame);
    }

    public GUIFrame getFrame(String frame_id){
        if(frame_builders == null)
            return GUIFrame.getCurrent();
        if(frame_builders.get(frame_id) == null)
            return GUIFrame.getCurrent();
        return frame_builders.get(frame_id).getFrame();
    }
}
