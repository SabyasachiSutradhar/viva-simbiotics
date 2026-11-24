import matplotlib
import matplotlib.pyplot as plt
import matplotlib.animation as animation
import subprocess
import os
import time
import pandas as pd
from matplotlib import style
from collections import OrderedDict
from kivy.uix.image import Image
from kivy.uix.behaviors import DragBehavior
from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.uix.screenmanager import ScreenManager, Screen, FadeTransition
from kivy.base import EventLoop 
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from kivy.uix.widget import Widget
from kivy.uix.treeview import TreeView, TreeViewNode
from kivy.uix.treeview import TreeViewLabel
from kivy.uix.button import Button
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.bubble import Bubble
from kivy.uix.label import Label
from kivy.config import Config
from kivy.uix.filechooser import FileChooserListView
from kivy.uix.dropdown import DropDown
from kivy.uix.actionbar import ActionButton
from kivy.graphics import Color, Rectangle
from kivy.uix.spinner import Spinner
from kivy.uix.switch import Switch
from kivy.adapters.simplelistadapter import SimpleListAdapter
from kivy.uix.listview import ListView
from kivy.adapters.listadapter import ListAdapter
from kivy.properties import ObjectProperty
from kivy.uix.listview import ListItemButton
from kivy.uix.slider import Slider
from kivy.properties import NumericProperty
from kivy.properties import ListProperty

from qWidgets import *
from qGrapher import *
from qTreeWidgets import *
from qOtherscreens import *
from qTutorial import *
from qColourManager import *
from qDescriptionManager import *
from qImageManager import *
from qSimulator import Simbiotics
from qModelEditor import *
import qEasybiotics

from ast import literal_eval
import subprocess
import time
import random
import os
import json
import glob
import copy
from ParameterSweepObject import ParameterSweepObject

global simbiotics
global simbiotics_library_file
global simbiotics_root


####################### SOME KIVY SETTINGS ###########################
Config.set('input', 'mouse', 'mouse,disable_multitouch')
Config.set('kivy', 'window_icon', 'resources/icon.png')
Config.set('kivy', 'exit_on_escape', '0')
Config.set('kivy', 'desktop', '1')
Config.set('kivy', 'log_dir', 'logs/easybiotics_log.txt')
#Config.set('graphics', 'window_state', 'maximized')
Config.write()
EventLoop.window.clear_color = (1, 1, 1, 1) 


################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		    Screen Manager					
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!

class MyScreenManager(ScreenManager):
    def new_colour_screen(self):
        name = str(time.time())
        s = ColourScreen(name=name, colour=[random.random() for _ in range(3)] + [1])
        self.add_widget(s)
        self.current = name



################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		    Kivy					
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!


simbiotics = Simbiotics()

class ScreenManagerApp(App):	
    description_manager = qDescriptionManager()
    description_manager.loadDefault()
	
    popup_title_font_size = NumericProperty(18)
    button_font_size = NumericProperty(20)
    label_font_size = NumericProperty(20)
    input_font_size = NumericProperty(20)
    tree_font_size = NumericProperty(20)
    tree_parent_font_size = NumericProperty(26)
    heading_font_size = NumericProperty(30)
    subheading_font_size = NumericProperty(26)
    subsubheading_font_size = NumericProperty(22)
    small_font_size = NumericProperty(17)
    large_font_size = NumericProperty(30)
    bubble_font_size = NumericProperty(40)
    file_bar_font_size = NumericProperty(22)
    property_font_size = NumericProperty(20)
    popup_title_font_size = NumericProperty(24)
    
    indent_level = NumericProperty(20)
    
    config_ratio = NumericProperty(0.15) 
    model_ratio = NumericProperty(0.25) 
    display_ratio = NumericProperty(0.6) 
    tab_scaling = NumericProperty(3) 
    property_row_height = NumericProperty(40) 
    font_scaling = NumericProperty(1) 
    
    
    model_parent_colour = ListProperty([0.67, 0.6, 0.6, 1.0])
    config_parent_colour = ListProperty([0.6, 0.55, 0.65, 0.95])
    panel_colour1 = ListProperty([0.62, 0.57, 0.81, 0.8])
    panel_colour2 = ListProperty([0.62, 0.47, 0.76, 0.8])
    panel_colour3 = ListProperty([0.42, 0.57, 0.71, 0.8])
    library_title_colour = ListProperty([0.65, 0.65, 0.78, 1.0])
    main_text_colour = ListProperty([1.0, 1.0, 1.0, 1.0])
    
    
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return True
		
    def scaleText(self, instance, value):
		self.font_scaling = value
		self.property_row_height = 40 + (2*value)
		
		model_edit_env = App.get_running_app().root.get_screen("model_edit")
		model_edit_env.refreshTree(False)
		model_edit_env.display_manager.updatePropertyWindow()
		model_edit_env.action_bar.canvas.ask_update()
		model_edit_env.current_popup.title_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_project.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_config.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_model.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_graphs.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_sweeps.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_run.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_visualisation.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_log.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_settings.font_size = App.get_running_app().fontsize("subheading_font_size")
		model_edit_env.filebar_help.font_size = App.get_running_app().fontsize("subheading_font_size")
		
    def fontsize(self, type):
		dp = getattr(self, type) + self.font_scaling
		return "{}dp".format(dp)
    
    def getEasybioticsVersion(self):
		return qEasybiotics.simbiotics_version
		
    def getSimbioticsVersion(self):
		return qEasybiotics.simbiotics_version
		
    def _on_file_drop(self, window, file_path):
		print("qSimbiotics - A file was dropped: ", file_path) 	
		
    def open_settings(self, *largs):
            pass
            
    def on_mouse_move(x, y, modifiers):
		app = App.get_running_app()
		if app.root.current == "graphical_edit":
			app.root.get_screen("graphical_edit").on_mouse_move(x, y, modifiers)
            
    def on_stop(self):
		pass
        # The Kivy event loop is about to stop, set a stop signal;
        # otherwise the app window will close, but the Python process will
        # keep running until all secondary threads exit.
        #self.root.stop.set()
                	
    def build(self):
        Window.clearcolor = (1, 1, 1, 1)
        #Window.size = (width, height)
        Window.bind(on_dropfile=self._on_file_drop)
        #Window.bind(mouse_pos=self.on_mouse_move)
        App.use_kivy_settings = False
        self.title = 'Easybiotics '+self.getSimbioticsVersion()+' - Simbiotics modelling interface'
        if Window.size[0] < 1280 or Window.size[1] < 1280:
			self.popup_title_font_size = 15
			self.button_font_size = 14
			self.label_font_size = 13
			self.input_font_size = 13
			self.tree_font_size = 16
			self.tree_parent_font_size = 19
			self.heading_font_size = 20
			self.subheading_font_size = 18
			self.subsubheading_font_size = 16
			self.small_font_size = 12
			self.large_font_size = 22
			self.bubble_font_size = 28
			self.file_bar_font_size = 15
			self.property_font_size = 14
			self.popup_title_font_size = 15
 
        root_widget = Builder.load_string('''
#:import FadeTransition kivy.uix.screenmanager.FadeTransition
#:import CheckBox kivy.uix.checkbox
#:import TreeView kivy.uix.treeview
#:import ScrollView kivy.uix.scrollview
#:import Window kivy.core.window 
#:import Splitter kivy.uix.splitter
#:import Factory kivy.factory.Factory

#:set color_button (0.55, 0.55, 0.87, 1.0)  # chiller
#:set color_button_pressed (0.45, 0.45, 0.67, 1.0)  # not as chill
#:set color_font   (0.957, 0.96, 0.943, 1)  # off white

<WrappedLabel@Label>:
    size_hint_y: None
    text_size: self.width, None
    height: self.texture_size[1] * 4
	
<DraggableLabel>:
	drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    cols: 1
    row_force_default: False
    
<DialogBanner>:
	header: the_header
	canvas.before:
        Color:
            rgb: 0.1, 0.15, 0.25
        Rectangle:
            size: self.size
            pos: self.pos
	GridLayout:
		cols: 2
		row_force_default: False
		DraggableLabel:
			id: the_header
			size_hint_x: 0.8
			size_hint_y: None
			height: 25
			pos: (root.pos[0] + self.width + (6*root.title_length), root.pos[1]+20)
			font_size: app.fontsize("subheading_font_size")
		DraggableButton:
			text: "x"
			font_size: app.fontsize("small_font_size")
			size_hint_x: None
			width: 25
			size_hint_y: None
			height: 25
			pos: (root.pos[0]+root.width-self.width*2, root.pos[1])
			on_press: app.root.get_screen("model_edit").closeDialog(root.dialog)
		TransparentLabel:
			size_hint_y: 0.8
		TransparentLabel:
			size_hint_y: 0.8
<Tooltip>:
    size_hint: None, None
    size: (450, 100)
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
            
<DraggableImageOld>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    
<DraggableImage>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: 0.5
    size_hint_x: 0.5

<SearchBox>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos

<ModelWidget>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    
<StaticCanvas>:
    size_hint_y: None
    size_hint_x: None
    width: app.root.get_screen("model_edit").width
    height: app.root.get_screen("model_edit").height
    cols: 10
    row_force_default: False
    canvas.before:
        Color:
            rgb: 1, 1, 1
        Rectangle:
            size: self.size
            pos: self.pos

<DraggableCanvas>:
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    width: app.root.get_screen("model_edit").width*2
    height: app.root.get_screen("model_edit").height*2
    drag_rectangle: self.x, self.y, self.width, self.height
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 1, 1, 1
        Rectangle:
            size: self.size
            pos: self.pos
                        
<DraggableButton>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
                                         
<DraggableControl>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos

			           
<DraggableGrid>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    label: the_label
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
    
    TransparentLabel:
		size_hint_y: None
		height: 25
	GridLayout:
		cols: 3
		row_force_default: False
		
		Image:
			source: root.dialog_image
			height: root.height / 3 
		Label:
			id: the_label
			font_size: app.fontsize("label_font_size")
		GridLayout:
			size_hint_x: None
			width: 100
			cols: 1
			Button:
				text: "close"
				on_press: app.root.get_screen("model_edit").closeDialog(root)
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
		GridLayout:
			size_hint_y: None
			height: 75
			cols: 3
			TransparentLabel:
			Button:
				text: "Continue"
				on_press: app.root.get_screen("model_edit").keyboard_manager.postContinue()
				
			TransparentLabel:
		
<DraggableGridWide>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    label: the_label
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
    TransparentLabel:
		size_hint_y: None
		height: 25
    GridLayout:
		cols: 2
		row_force_default: False
		Image:
			source: root.dialog_image
			height: root.height / 3 
		GridLayout:
			size_hint_x: None
			width: 100
			cols: 1
			row_force_default: False
			Button:
				text: "close"
				on_press: app.root.get_screen("model_edit").closeDialog(root)
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
			TransparentLabel:
				size_hint_y: None
				height: 50
				
    Label:
		id: the_label
		font_size: app.fontsize("label_font_size")
	GridLayout:
		size_hint_y: None
		height: 75
		cols: 3
		TransparentLabel:
		Button:
			text: "Continue"
			on_press: app.root.get_screen("model_edit").keyboard_manager.postContinue()
		TransparentLabel:
	
<DraggableGridWideNoImage>:
    drag_rectangle: self.x, self.y, self.right, self.top
    drag_timeout: 1000000000000000
    drag_distance: 0
    allow_stretch: False
    keep_ratio: True
    size_hint_y: None
    size_hint_x: None
    label: the_label
    width: app.root.get_screen("model_edit").width/2
    height: app.root.get_screen("model_edit").height/2
    cols: 1
    row_force_default: False
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
    TransparentLabel:
		size_hint_y: None
		height: 25
    Label:
		id: the_label
		font_size: app.fontsize("label_font_size")
	GridLayout:
		size_hint_y: None
		height: 75
		cols: 3
		TransparentLabel:
		Button:
			text: "Continue"
			on_press: app.root.get_screen("model_edit").keyboard_manager.postContinue()
		TransparentLabel:
						   

             
<Draggable>:
    remove_on_drag: False

    size_hint: None, None
    size: (500, 400)
    canvas.before:
        Color:
            rgb: 0.2, 0.25, 0.35
        Rectangle:
            size: self.size
            pos: self.pos
    
   
<DialogBox>:
    size_hint: None, None                     
<MySpinnerOption@SpinnerOption>:
    background_color: color_button if self.state == 'down' else color_button_pressed
    background_down: 'atlas://data/images/defaulttheme/button'
    color: color_font
    
<LineRectangle>:
    canvas:
        Color:
            rgba: 1, 1, 1, .9
        Line:
            width: 2.
            rectangle: (self.x, self.y, self.width, self.height)
    Label:
        center: root.center
        text: ''
                       
<cut_copy_paste>
    size_hint: (None, None)
    size: (160, 120)
    pos_hint_x: None
    pos_hint_y: None
    BubbleButton:
        text: 'Cut'
    BubbleButton:
        text: 'Copy'
    BubbleButton:
        text: 'Paste'
        
<add_module_minus_only>
    size_hint: (None, None)
    size: (340, 120)
    pos_hint_x: None
    pos_hint_y: None
    copy: copy_button
    paste: paste_button
    delete: delete_button
    BubbleButton:
        text: 'Copy'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").keyboard_manager.copyCurrentModule()
        id: copy_button
    BubbleButton:
        text: 'Paste'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").keyboard_manager.pasteModule()
        id: paste_button
    BubbleButton:
        text: 'Export'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").exportModule()
        id: delete_button
    BubbleButton:
        text: 'Delete'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").removeModuleCheck()
        id: delete_button
        
<add_module_plus_only>
    size_hint: (None, None)
    size: (160, 120)
    pos_hint_x: None
    pos_hint_y: None
    paste: paste_button
    BubbleButton:
        text: 'Add'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").open_popup("load_module")
    BubbleButton:
        text: 'Paste'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").keyboard_manager.pasteModule()
        id: paste_button
               
<add_module>
    size_hint: (None, None)
    size: (160, 120)
    pos_hint_x: None
    pos_hint_y: None
    BubbleButton:
        text: 'Add'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").open_popup("load_module")
    BubbleButton:
        text: 'Delete'
        font_size: app.fontsize("label_font_size")
        on_press: app.root.get_screen("model_edit").removeModuleCheck()


<MyTreeViewLabel@TreeViewLabel>:
    color: 0, 0, 0, 1
    background_color: 0.1, 0.1, 0.1, 0.1

<SearchViewButton@ListItemButton>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    
<TreeViewButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    #bcolor: 1, 1, 1, 1
    
<SelectGraphButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    bcolor: 1, 1, 1, 1
    
<SelectParameterButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    bcolor: 1, 1, 1, 1
    
<LoadWalkthroughButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    bcolor: 1, 1, 1, 1
    
<LoadExampleBenchButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    bcolor: 1, 1, 1, 1

<LoadExampleButton@Button,TreeViewLabel>
    color: 1, 1, 1, 1
    background_color: 0.1, 0.1, 0.1, 0.1
    bcolor: 1, 1, 1, 1

<CustomTreeView@TreeView>
    color: 0, 0, 0, 1

<MyCheckBox>

<MyToggleButton@ToggleButton>:
<MySwitch@Switch>:

<SearchInput@TextInput>:
    font_size: app.fontsize("label_font_size")
    write_tab: False

<MyTextInput@TextInput>:
    on_touch_down: root.edit()
    font_size: app.fontsize("input_font_size")
    write_tab: False
    
<AppendButton@Button>
    name: 'button'
    
<CustButton@Button>
    name: 'button'
    font_size: app.fontsize("button_font_size")
    background_color: 0.45, 0.45, 0.52, 0.7
    color: 0.6, 0.7, 0.8, 0.9
    size: 1, 1

<FileBarButton@Button>
    font_size: app.fontsize("heading_font_size")
    color: 1, 1, 1, 1
    size: 1, 1

<ModuleAddButton@Button>
    name: 'button'
    font_size: app.fontsize("button_font_size")
    color: 1, 1, 0.5, 1
    size: 1, 1
    on_press: app.root.get_screen("model_edit").addTheClickedModule(self.text)

<ComplexModuleAddButton@Button>
    name: 'button'
    font_size: app.fontsize("button_font_size")
    color: 1, 1, 1, 1
    size: 1, 1
    on_press: app.root.get_screen("model_edit").addTheClickedComplexModule(self.text, root)
   
    
<SpinnerWithTarget@Spinner>:
    color: 1, 1, 1, 1
    
<CustLabel@Label>:
    color: 1, 1, 1, 1

<DisplayLabel@Label>:
    color: 0, 0, 0, 1
    size_hint_y: None
    height: self.texture_size[1]
    text_size: self.width * 0.7, None
    text: root.text
    font_size: app.fontsize("label_font_size")

<TransparentLabel@Label>:
    bcolor: 1, 0, 0, 0  
    canvas.before:
        Color:
            rgba: self.bcolor
        Rectangle:
            pos: self.pos
            size: self.size
            
<FontSizePopup@Popup>:
    font_size: slider_id.value
    title_size: app.fontsize("subheading_font_size")
    size_hint: (.35, .1)
    pos_hint: {'center_x': .5, 'center_y': 0.5}
    title: "  Font scaling: " + str(((slider_id.value + 13)/25)*2)
    on_dismiss: root.onDismiss
    Slider:
        min: -12
        max: 12
        value: app.font_scaling
        step: 1.0
        id: slider_id
        
<RunPopup@Popup>:
    size_hint: 0.8, 0.8
    title: "Run Simbiotics"
    title_size: app.fontsize("popup_title_font_size")
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    BoxLayout:
        id: box
        orientation: "vertical"
        padding: 10
        spacing: 10
        model_file: model_file_input
        config_file: config_file_input
        parameter_file: parameter_file_input
        results_directory: results_directory_input

        BoxLayout:
            Label:
                text: "model file: "
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: model_file_input
                font_size: app.fontsize("input_font_size")
                multiline: False
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "browse"
                font_size: app.fontsize("button_font_size")
                on_press: root.open_popup("model_file")

        BoxLayout:
            Label:
                text: "configuration file: "
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: config_file_input
                font_size: app.fontsize("input_font_size")
                multiline: False
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "browse"
                font_size: app.fontsize("button_font_size")
                on_press: root.open_popup("config_file")
 
        BoxLayout:
            Label:
                text: "parameter file: "
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: parameter_file_input
                font_size: app.fontsize("input_font_size")
                multiline: False
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "browse"
                font_size: app.fontsize("button_font_size")
                on_press: root.open_popup("parameter_file")
 
        BoxLayout:
            Label:
                text: "results directory: "
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: results_directory_input
                font_size: app.fontsize("input_font_size")
                multiline: False
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "browse"
                font_size: app.fontsize("button_font_size")
                on_press: root.open_popup("results_directory")

        BoxLayout:
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Back'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").closePopup()
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "Run"
                font_size: app.fontsize("button_font_size")
                on_press: root.run()

<CheckRemovePopup@Popup>
	size_hint: 0.4, 0.2
    title: "Remove module?"
    title_size: app.fontsize("popup_title_font_size")
    popup_id: "check_remove_popup"
    grid: the_grid
    on_dismiss: root.onDismiss
    GridLayout:
        id: the_grid
        cols: 1
        FloatLayout:
			DisplayLabel:
				pos_hint: {'top': 0.15, 'right': 1.075}
				id: add_module_info_display
				color: 1, 1, 1, 1
				font_size: app.fontsize("subheading_font_size")
				text: "Are you sure you want to remove the module?"
        TransparentLabel:
        TransparentLabel:
        TransparentLabel:
		GridLayout:
			id: the_grid
			cols: 5
			row_force_default: True
			row_default_height: root.height / 10
			TransparentLabel:
			CustButton:
				background_color: 0.35, 0.29, 0.41, 0.75
				id: info_button
				opacity: 1
				size_hint: 2.0, 1.2
                font_size: app.fontsize("heading_font_size")
				on_press: app.root.get_screen('model_edit').removeModule(root)
				text: "Yes"
			TransparentLabel:
			CustButton:
				background_color: 0.35, 0.29, 0.41, 0.75
				id: info_button
				opacity: 1
				size_hint: 2.0, 1.2
                font_size: app.fontsize("heading_font_size")
				on_press: app.root.get_screen('model_edit').closePopupAndBubble(root)
				text: "No"	
			TransparentLabel:		
        
<ViewMoreInfoPopup@Popup>
	size_hint: 0.85, 0.7
    title: "Module information"
    title_size: app.fontsize("popup_title_font_size")
    popup_id: "view_more_info_popup"
    grid: the_grid
    the_title: the_title_label
    on_dismiss: root.onDismiss
    GridLayout:
        id: the_grid
        cols: 1
        row_force_default: True
        row_default_height: root.height / 10
        Label:
			id: the_title_label
			text: ""
			font_size: app.fontsize("label_font_size")
			size_hint_y: None
			height: root.height * .1
			pos_hint: {'top': 1, 'right': 0.25}
        GridLayout:
			id: the_grid
			cols: 2
			row_force_default: True
			row_default_height: root.height / 1.5

        
<AddAModulePopup@Popup>
    size_hint: 0.8, 0.8
    title: "Add module"
    title_size: app.fontsize("popup_title_font_size")
    popup_id: "add_module_popup"
    tree: the_tree
    grid: the_grid
    property_grid: the_property_grid
    the_text: add_module_info_display
    the_description: add_module_description_display
    the_display_label: display_label
    the_add_module_grid: add_module_grid
    #the_info_button: info_button
    on_dismiss: root.onDismiss
    auto_dismiss: False
    search_input: library_search_input
    GridLayout:
        id: the_grid
        cols: 1
        row_force_default: True
        row_default_height: root.height / 1.5
        FloatLayout:
            GridLayout:
                pos_hint: {'top': 1, 'right': 1}
                id: the_grid
                cols: 2
                ScrollView:
                    id: kr_scroll
                    do_scroll_x: False
                    size_hint: (1, 1)
                    height: 400
                    TreeView:
                        id: the_tree
                        root_options: { 'text': 'Library', 'font_size': app.fontsize("tree_parent_font_size"), 'color': app.library_title_colour}
                        hide_root: False
                        size_hint_y: None
                        indent_level: 20
                        height: self.parent.height*6
                GridLayout:
					id: add_module_grid
                    cols: 1
                    pos_hint: {'top': 0.96, 'right': 1}
                    size_hint_y: None
                    height: 25
                    DisplayLabel:
                        id: add_module_info_display
                        color: 1, 1, 1, 1
                        text: ""
                        font_size: app.fontsize("label_font_size") * 2
                    DisplayLabel:
                        pos_hint: {'top': 0.9, 'right': 1}
					    size_hint: 0.15, 0.4
                        id: add_module_description_display
                        color: 1, 1, 1, 1
                        text: ""
                        font_size: app.fontsize("label_font_size") * 2
                    GridLayout:
					    cols: 4
                        pos_hint: {'top': 0.84, 'right': 1}
					    size_hint: 0.15, 0.15
						TransparentLabel:
                        #Button:
                        #    background_color: 0.55, 0.49, 0.51, 0.8
						#    id: info_button
						#    opacity: 0
					    #    size_hint: 0.5, 0.5
					    #    on_press: app.root.get_screen('model_edit').open_popup("view_more_info")
                        #    text: "See more info"
                            font_size: app.fontsize("button_font_size")
                    HSeparator:
                    HSeparator:
                    HSeparator:
                    HSeparator:
                    HSeparator:
                    DisplayLabel:
						opacity: 0
                        text: "Parameters"
                        font_size: app.fontsize("subheading_font_size")
                        id: display_label
                        color: 1, 0.8, 0.8, 0.8
                        pos_hint: {'top': 0.75, 'right': 1}
                    ScrollView
                        pos_hint: {'top': 0.5, 'right': 0.9}
                        size_hint: 1, 1
                        height: root.height * 2
                        GridLayout:
                            id: the_property_grid
                            cols: 2
                            size_hint: 1, None
                            height: root.height * 2
                        
        FloatLayout:
            id: the_grid
            cols: 3
            row_force_default: True
            row_default_height: 20
            Label:
				text: "Search:"
				font_size: app.fontsize("button_font_size")
				pos_hint: {'top': 0.95, 'right': 0.08}
				size_hint: (None, None)
				width: 100
				height: 50
			SearchInput:
				pos_hint: {'top': 0.95, 'right': 0.2}
				size_hint: 0.1, 0.05
				id: library_search_input
				text: ""
				func: app.root.get_screen("model_edit").openSearch
				args: {'mode':'all'}
            Button:
                name: 'button'
                text: "Add"
                background_color: 0.55, 0.49, 0.51, 0.8
                color: [1, 1, 1, 1]
                font_size: app.fontsize("button_font_size")
                size_hint: (.2, .1)
                pos_hint: {'top': 0.95, 'right': 0.775}
                on_press: root.addSelectedModule(root)
            Button:
                name: 'button'
                text: "Exit"
                font_size: app.fontsize("button_font_size")
                background_color: 0.55, 0.49, 0.51, 0.8
                color: [1, 0.8, 0.85, 0.9]
                size_hint: (.2, .1)
                pos_hint: {'top': 0.95, 'right': 0.975}
                on_press: root.dismiss()
                
<Separator@Widget>:
    canvas:
        Color:
            rgba: 0, 0, 0, 0
        Rectangle:
            pos: self.pos
            size: self.size

<HSeparator@Separator>:
    size_hint_y: None
    height: 2

<VSeparator@Separator>:
    size_hint_x: None
    width: 2
    
<BuilderPopup@Popup>
	size_hint: .75, .5
    on_dismiss: root.onDismiss
	
<FocusGraphPropertyPopup@Popup>
	size_hint: .75, .4
    on_dismiss: root.onDismiss
	
<FocusPropertyPopup@Popup>
	size_hint: .75, .4
    on_dismiss: root.onDismiss
	
<FileTreePopup@Popup>
    size_hint: .5, .5
    title: "Simbiotics"
    title_size: app.fontsize("popup_title_font_size")
    tree: the_tree
    grid: the_grid
    on_dismiss: root.onDismiss
    GridLayout:
        id: the_grid
        cols: 1
        GridLayout:
            id: the_grid
            cols: 3
            height: '48dp'
            size_hint: .2, .2
            pos_hint: {'bottom': 0.5 + self.size_hint[1]/2, 'right': 1}
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "Add"
                color: [1, 1, 1, 1]
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "Remove"
                color: [1, 1, 1, 1]
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: "Edit"
                color: [1, 1, 1, 1]
        ScrollView:
            id: kr_scroll
            do_scroll_x: False
            TreeView:
                id: the_tree
                root_options: { 'text': 'Library', 'font_size': app.fontsize("tree_parent_font_size"), 'color': [1, 1, 1, 1]}
                hide_root: False
                size_hint_y: None
                indent_level: 20
                height: self.parent.height*20

<OpenEditModelPopup@Popup>
    size_hint: .75, .75
    title: "Load Model"
    title_size: app.fontsize("popup_title_font_size")
    tree: the_tree
    grid: the_grid
    inner_grid: the_inner_grid
    the_text: model_file_input
    the_dir: dir_input
    popup_id: "open_edit"
    file_label: the_file_label
    on_dismiss: root.onDismiss
    GridLayout:
        id: the_grid
        cols: 1
        GridLayout:
            id: the_inner_grid
            cols: 3
            size_hint: 1, .3
			row_force_default: True
			row_default_height: root.height / 15
            CustLabel:
                font_size: app.fontsize("label_font_size")
                text: "Directory: "
            MyTextInput:
                id: dir_input
                font_size: app.fontsize("input_font_size")
                multiline: False
                text: app.root.get_screen("model_edit").model_dir
            TransparentLabel:
            CustLabel:
                font_size: app.fontsize("label_font_size")
                text: "Model file: "
                id: the_file_label
            MyTextInput:
                id: model_file_input
                font_size: app.fontsize("input_font_size")
                multiline: False
			TransparentLabel:
			TransparentLabel:
			Button:
				name: 'button'
				font_size: app.fontsize("subheading_font_size")
				text: "browse"
				background_color: 0.65, 0.65, 0.8, 0.8
				on_press: app.root.get_screen("model_edit").browse_folder(root.the_text, root.the_dir)    
			TransparentLabel:
			TransparentLabel:
		TransparentLabel:
			size_hint_y: None
			height: root.height/20
        ScrollView:
            id: kr_scroll
            do_scroll_x: False
            TreeView:
                id: the_tree
                root_options: { 'text': 'Examples', 'font_size': app.fontsize("tree_parent_font_size"), 'color': [1, 1, 1, 1]}
                hide_root: False
                size_hint_y: None
                indent_level: 8
                height: self.parent.height*20

<EmptyGridPopup@Popup>
    size_hint: .8, .7
    title: ""
    key: ""
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    on_dismiss: root.onDismiss(root)
    GridLayout:
        cols: 3
        id: the_grid

<ManageSimulationsPopup@Popup>
    size_hint: .8, .7
    title: "Manage simulations"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 3
        id: the_grid

<EditGraphsPopup@Popup>
    on_dismiss: root.onDismiss
    size_hint: .5, .7
    title: "Edit graph objects"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    inner_grid: the_inner_grid
    scroll_view: scroll_view_obj
	GridLayout:
		cols: 1
		row_force_default: False
		GridLayout:
			row_force_default: False
			cols: 2
			id: the_grid
			size_hint_y: None
			ScrollView:
				id: scroll_view_obj
				size_hint_y: None
				height: root.height * 0.5
			GridLayout:
				cols: 2
				id: the_inner_grid
				height: root.height/10
		TransparentLabel:
			height: root.height/10	
		TransparentLabel:
			height: root.height/10
		Label:
			height: root.height/15
			multiline: True
			font_size: app.fontsize("small_font_size")
			text: app.description_manager.getEditGraphsDescription()
            
<EditParameterSweepPopup@Popup>
    on_dismiss: root.onDismiss
    size_hint: .5, .7
    title: "Edit parameter sweep objects"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    inner_grid: the_inner_grid
    scroll_view: scroll_view_obj
    GridLayout:
		cols: 1
		row_force_default: False
		GridLayout:
			row_force_default: False
			cols: 2
			id: the_grid
			size_hint_y: None
			ScrollView:
				id: scroll_view_obj
				size_hint_y: None
				height: root.height * 0.5
			GridLayout:
				cols: 2
				id: the_inner_grid
				height: root.height/10
		TransparentLabel:
			height: root.height/10	
		TransparentLabel:
			height: root.height/10
		Label:
			height: root.height/15
			multiline: True
			font_size: app.fontsize("small_font_size")
			text: app.description_manager.getEditParameterSweepDescription()
   
<RunLiveGraphsPopup@Popup>
    size_hint: .8, .7
    title: "Run with live graph plotting"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    scroll_view: scroll_view_obj
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
		GridLayout:
			cols: 2
			id: the_grid
			ScrollView:
				id: scroll_view_obj
				size_hint_y: None
				height: root.height/1.5
			GridLayout:
				cols: 2
				id: the_inner_grid
				Label:
					text: "Model file:"
					font_size: app.fontsize("label_font_size")
					size_hint_y: None
					height: root.height/15
				MyTextInput:
					readonly: True
					text: app.root.get_screen("model_edit").model_file
					font_size: app.fontsize("input_font_size")
					size_hint_y: None
					height: root.height/15
			GridLayout:
				cols: 2
				Button:
					name: 'button'
					font_size: app.fontsize("large_font_size")
					text: "+"
					on_press: app.root.get_screen("model_edit").graph_manager.attachGraph(root)
					size_hint_y: None
					height: 50
				Button:
					name: 'button'
					font_size: app.fontsize("large_font_size")
					text: "-"
					on_press: app.root.get_screen("model_edit").graph_manager.dettachGraph(root)
			GridLayout:
				cols: 2
				Button:
					name: 'button'
					font_size: app.fontsize("button_font_size")
					text: "Run with custom graph"
					background_color: 0.65, 0.65, 0.8, 0.8
					on_press: app.root.get_screen("model_edit").open_popup("run_single_graph")
					size_hint_y: None
					height: 50
				Button:
					name: 'button'
					font_size: app.fontsize("button_font_size")
					text: "Run"
					background_color: 0.65, 0.65, 0.8, 0.8
					on_press: app.root.get_screen("model_edit").runAndAnalyseMultiGraph(root)
					size_hint_y: None
					height: 50
		TransparentLabel:
		TransparentLabel:
		Label:
			multiline: True
			font_size: app.fontsize("label_font_size")
			text: app.description_manager.getGraphsDescription()
			             
<RunParameterSweepPopup@Popup>
    size_hint: .8, .7
    title: "Run parameter sweep"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    scroll_view: scroll_view_obj
    #separate_models: separate_models_switch
    parallel_models: parallel_models_switch
    #plot_graphs: graphs_switch
    on_dismiss: app.onDismiss
    GridLayout:
        cols: 1
		GridLayout:
			cols: 2
			id: the_grid
			ScrollView:
				id: scroll_view_obj
				size_hint_y: None
				height: root.height/1.5
			GridLayout:
				cols: 2
				id: the_inner_grid
				Label:
					text: "Model file:"
					font_size: app.fontsize("label_font_size")
					size_hint_y: None
					height: root.height/15
				MyTextInput:
					readonly: True
					text: app.root.get_screen("model_edit").model_file
					size_hint_y: None
					font_size: app.fontsize("input_font_size")
					height: root.height/15
				Label:
					text: "Results directory:"
					font_size: app.fontsize("label_font_size")
					size_hint_y: None
					height: root.height/15
				MyTextInput:
					readonly: True
					text: app.root.get_screen("model_edit").parameter_sweep_results_dir
					size_hint_y: None
					font_size: app.fontsize("input_font_size")
					height: root.height/15
				#Label:
				#	text: "Run each sweep separately?:"
				#	font_size: app.fontsize("label_font_size")
				#	size_hint_y: None
				#	height: root.height/15
				#Switch:
				#	id: separate_models_switch
				Label:
					text: "Run all models in parallel?:"
					font_size: app.fontsize("label_font_size")
					size_hint_y: None
					height: root.height/15
				Switch:
					id: parallel_models_switch
				#Label:
				#	text: "Plot the graphs attached in 'Run with live graph plotting'?:"
				#	font_size: app.fontsize("label_font_size")
				#	size_hint_y: None
				#	height: root.height/15
				#Switch:
				#	id: graphs_switch
			GridLayout:
				cols: 2
				Button:
					name: 'button'
					text: "+"
					font_size: app.fontsize("large_font_size")
					on_press: app.root.get_screen("model_edit").parameter_sweeper.attachParameterSweep(root)
					size_hint_y: None
					height: 50
				Button:
					name: 'button'
					font_size: app.fontsize("large_font_size")
					text: "-"
					on_press: app.root.get_screen("model_edit").parameter_sweeper.dettachParameterSweep(root)
			GridLayout:
				cols: 2
				Button:
					name: 'button'
					text: "Generate model files"
					font_size: app.fontsize("button_font_size")
					background_color: 0.65, 0.65, 0.8, 0.8
					on_press: app.root.get_screen("model_edit").parameter_sweeper.generateModelsForParameterSweep(root)
					size_hint_y: None
					height: 50
				Button:
					name: 'button'
					text: "Run parameter sweep"
					font_size: app.fontsize("button_font_size")
					background_color: 0.65, 0.65, 0.8, 0.8
					on_press: app.root.get_screen("model_edit").parameter_sweeper.runModelsForParameterSweep(root)
					size_hint_y: None
					height: 50
		TransparentLabel:
		TransparentLabel:
		Label:
			multiline: True
			font_size: app.fontsize("label_font_size")
			text: app.description_manager.getParameterSweepDescription()
			            
<RunAndAnalysePopup@Popup>
    on_dismiss: root.onDismiss
    size_hint: .7, .6
    title: "Run and Analyse"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    exporter_path: the_exporter_path
    column: the_text_input
    column2: the_text_input2
    GridLayout:
        cols: 1
        id: the_grid
        Label:
            text: "Select an exporter and enter the column id you want to plot"
            font_size: app.fontsize("heading_font_size")
        GridLayout:
            cols: 2
            Label:
                text: "Data file:"
                font_size: app.fontsize("subheading_font_size")
            MyTextInput:
                id: the_exporter_path
                font_size: app.fontsize("subheading_font_size")
                multiline: False
            Label:
                text: "Column A id (x):"
                font_size: app.fontsize("subheading_font_size")
            MyTextInput:
                id: the_text_input
                font_size: app.fontsize("subheading_font_size")
                multiline: False
            Label:
                text: "Column B id (y):"
                font_size: app.fontsize("subheading_font_size")
            MyTextInput:
                id: the_text_input2
                font_size: app.fontsize("subheading_font_size")
                multiline: False

<NewWorkbenchPopup@Popup>
    size_hint: .6, .2
    title: "New project"
    title_size: app.fontsize("popup_title_font_size")
    file_name: the_file_name
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        GridLayout:
			cols: 2
			Label:
				text: "File name:"
				font_size: app.fontsize("label_font_size")
			MyTextInput:
				id: the_file_name
				font_size: app.fontsize("input_font_size")
				multiline: False
				text: "my_project.json"
        Button:
            id: the_exporter_path
            font_size: app.fontsize("button_font_size")
            background_color: 0.45, 0.45, 0.52, 0.7
            on_press: app.root.get_screen("model_edit").workbench_manager.newWorkbench(root)
			text: "Create new project"

<CreateEnvironmentInterfacePopup@Popup>
    size_hint: .7, .5
    title: "Create an environment interface"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    axis: the_axis_spinner
    axis_face: the_axis_face_spinner
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid 
        Label:
            text: "Select the boundary interface for the fluxes"  
            font_size: app.fontsize("subheading_font_size")
        GridLayout:
            cols: 2
            Label:
                text: "Axis"
                font_size: app.fontsize("label_font_size")
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: app.fontsize("label_font_size")
                text: "...axis"
                values: ["X", "Y","Z"]
                id: the_axis_spinner 
            Label:
                text: "Axis face"
                font_size: app.fontsize("label_font_size")
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: app.fontsize("label_font_size")
                text: "...axis face"
                values: ["MIN", "MAX"]
                id: the_axis_face_spinner 
        CustButton:
            background_color: 0.45, 0.45, 0.52, 0.7
            font_size: app.fontsize("button_font_size")
            text: "Add environment interface"
            on_press: app.root.get_screen("model_edit").addEnvironmentInterface()
 
<CreateSitePopup@Popup>
    size_hint: .5, .3
    title: "Create a binding site (adhesin/receptor etc...)"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    site_id: the_site_id
    inherited: the_inherited
    GridLayout:
        cols: 1
        id: the_grid 
        Label:
            text: "Set an id for the binding site, and whether it is inherited by daughter cells"  
			font_size: app.fontsize("label_font_size")
        GridLayout:
            cols: 2
            Label:
                text: "site id"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                font_size: app.fontsize("input_font_size")
                id: the_site_id 
            Label:
                text: "inherited"
                font_size: app.fontsize("label_font_size")
            Switch:
                id: the_inherited
                active: True
        CustButton:
            background_color: 0.45, 0.48, 0.60, 0.85
            font_size: app.fontsize("button_font_size")
            text: "Add binding site"
            on_press: app.root.get_screen("model_edit").addBindingSite()

<SelectDefinition@Popup>
    size_hint: .6, .4
    title: ""
    title_size: app.fontsize("popup_title_font_size")
    the_grid: the_grid_obj
    spinner: the_spinner
    label: the_label
    label1: inner_label_1
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid_obj 
        Label:
            id: the_label
            font_size: app.fontsize("subheading_font_size")
            text: "Select one of the defined species (they are defined in the main 'species' folder) and set a flux rate"  
        GridLayout:
            cols: 2
            Label:
                id: inner_label_1
                text: "Chemical id"
                font_size: app.fontsize("label_font_size")
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: app.fontsize("label_font_size")
                text: "..."
                font_size: app.fontsize("label_font_size")
                values: []
                id: the_spinner 
                                  
<CreateFluxPopup@Popup>
    size_hint: .7, .5
    title: "Create a flux"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    spinner: the_spinner
    rate: the_rate
    label: the_label
    label1: inner_label_1
    label2: inner_label_2
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid 
        Label:
            id: the_label
            text: "Select one of the defined species (they are defined in the main 'species' folder) and set a flux rate"  
			font_size: app.fontsize("label_font_size")
        GridLayout:
            cols: 2
            Label:
                id: inner_label_1
                text: "Chemical id"
                font_size: app.fontsize("label_font_size")
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: app.fontsize("label_font_size")
                text: "...species"
                values: []
                id: the_spinner 
            Label:
                id: inner_label_2
                text: "Flux rate"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_rate
                font_size: app.fontsize("input_font_size")
        CustButton:
            background_color: 0.45, 0.45, 0.52, 0.7
            font_size: app.fontsize("button_font_size")
            text: "Add flux"
            on_press: app.root.get_screen("model_edit").addFlux()
            
<CreateMembraneFluxPopup@Popup>
    size_hint: .9, .6
    title: "Create a membrane transport flux"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    spinner: the_spinner
    rate: the_rate
    osmotic: the_osmotic
    poisson: the_poisson
    interpolated: the_interpolated
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid 
        Label:
            text: "Select one of the defined chemical species (they are defined in the main 'chemicals' folder), set a flux rate and whether it's an active or passive transport mechanism"  
        	font_size: app.fontsize("label_font_size")
        GridLayout:
            cols: 2
            Label:
                text: "Chemical id"
                font_size: app.fontsize("label_font_size")
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: app.fontsize("label_font_size")
                text: "...species"
                values: []
                id: the_spinner 
            Label:
                text: "Flux rate"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_rate
                font_size: app.fontsize("input_font_size")
            Label:
                text: "osmotic"
                font_size: app.fontsize("label_font_size")
            Switch:
                id: the_osmotic
            Label:
                text: "poisson"
                font_size: app.fontsize("label_font_size")
            Switch:
                id: the_poisson
            Label:
                text: "interpolated"
                font_size: app.fontsize("label_font_size")
            Switch:
                id: the_interpolated
        CustButton:
            background_color: 0.45, 0.45, 0.52, 0.7
            font_size: app.fontsize("button_font_size")
            text: "Add membrane flux"
            on_press: app.root.get_screen("model_edit").addMembraneFlux()
                                 
<SelectModulePopup@Popup>
    size_hint: .7, .3
    title: "Select a module"
    title_size: app.fontsize("popup_title_font_size")
    grid: another_grid
    spinner: the_spinner
    label: the_label
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid
        Label:
			id: the_label
            text: "Select one of the defined behaviours modules (they are defined in the main 'behaviours' folder)"
			font_size: app.fontsize("label_font_size")
		GridLayout:
			id: inner_grid
			cols: 3
			TransparentLabel:
				size_hint: (None, 1)
				width: root.width / 8
			Spinner:
				background_color: 0.65, 0.48, 0.48, 0.85
				font_size: 16
				text: "...select a behaviour"
				font_size: app.fontsize("label_font_size")
				values: []
				id: the_spinner 
			TransparentLabel:
				size_hint: (None, 1)
				width: root.width / 8
			TransparentLabel:
				size_hint: (None, 1)
				width: root.width / 8
			TransparentLabel:
			TransparentLabel:
				size_hint: (None, 1)
				width: root.width / 8
			TransparentLabel:
				size_hint: (None, 1)
				width: root.width / 8
			GridLayout:
				cols: 2
				id: another_grid
		TransparentLabel:
			size_hint: (1, None)
			height: root.height / 10
		
        
<AddBoundaryPopup@Popup>
    size_hint: .5, .5
    title: "Select a boundary"
    title_size: app.fontsize("popup_title_font_size")
    the_axis: boundary_axis_spinner
    the_axis_face: boundary_axis_face_spinner
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        GridLayout:
            cols: 4
            CustLabel:
                font_size: 16
                text: "Axis: "
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: 16
                text: "Axis"
                values: ["X", "Y", "Z"]
                id: boundary_axis_spinner
            CustLabel:
                font_size: 16
                text: "Axis face: "
            Spinner:
                background_color: 0.65, 0.48, 0.48, 0.85
                font_size: 16
                text: "Axis face"
                values: ["MIN", "MAX"]
                id: boundary_axis_face_spinner
        Button:
            name: 'button'
            background_color: 0.45, 0.45, 0.52, 0.7
            text: 'Create'
            font_size: 16
            on_release: app.root.get_screen("model_edit").addBoundary(root)

<AddItemPopup@Popup>
    size_hint: .5, .5
    title: ""
    title_size: app.fontsize("popup_title_font_size")
    the_text: the_text_input
    the_text2: the_text_input2
    the_label: the_label_display
    the_label2: the_label_display2
    on_dismiss: root.onDismiss
    the_grid: grid
    GridLayout:
        cols: 2
        id: grid
        CustLabel:
            font_size: 16
            id: the_label_display
            text: "species name: "
            font_size: app.fontsize("label_font_size")
        MyTextInput:
            id: the_text_input
            font_size: 16
            multiline: False
        CustLabel:
            font_size: 16
            id: the_label_display2
            text: "species name: "
            font_size: app.fontsize("label_font_size")
        MyTextInput:
            id: the_text_input2
            font_size: 16
            multiline: False
		
<AlertPopup@Popup>
	size_hint: .8, .2
	title: "Alert"
    title_size: app.fontsize("popup_title_font_size")
    the_text: the_label
    on_dismiss: root.onDismiss
    CustLabel:
		id: the_label
		text: ""
		font_size: app.fontsize("label_font_size")
	
<AddSpeciesPopup@Popup>
    size_hint: .5, .5
    title: "Define a species"
    title_size: app.fontsize("popup_title_font_size")
    the_text: species_id_input
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        CustLabel:
            text: "species name: "
			font_size: app.fontsize("label_font_size")
        MyTextInput:
            id: species_id_input
            font_size: 16
			font_size: app.fontsize("input_font_size")
            multiline: False
        GridLayout:
            cols: 2
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
				font_size: app.fontsize("button_font_size")
                text: "create"
				font_size: app.fontsize("button_font_size")
                on_press: app.root.get_screen("model_edit").addSpecies(root)
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
				font_size: app.fontsize("button_font_size")
                text: "cancel"
                on_press: root.cancel()

<AddCustomPopup@Popup>
    size_hint: .5, .5
    title: "Add custom data"
    title_size: app.fontsize("popup_title_font_size")
    custom_id: id_input
    custom_data: data_input
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        CustLabel:
            font_size: 16
            text: "Warning - only use if advanced user"
			font_size: app.fontsize("subheading_font_size")
        GridLayout:
            cols: 2
            CustLabel:
				font_size: app.fontsize("label_font_size")
                text: "id: "
            TextInput:
                id: id_input
                font_size: 16
				font_size: app.fontsize("input_font_size")
                multiline: False
            CustLabel:
                text: "data: "
				font_size: app.fontsize("label_font_size")
            TextInput:
                id: data_input
                font_size: 16
				font_size: app.fontsize("input_font_size")
                multiline: False
        Button:
            name: 'button'
            background_color: 0.45, 0.45, 0.52, 0.7
            text: "create"
			font_size: app.fontsize("button_font_size")
            on_press: app.root.get_screen("model_edit").addCustom(root)

<SaveGeneralPopup@Popup>
    size_hint: .5, .15
    title: "Save"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    inner_grid: the_inner_grid
    file_name: model_file_name_input
    file_name2: model_file_name_input2
    the_label: the_label_display
    the_label2: the_label_display2
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid
        GridLayout:
            id: the_inner_grid
            cols: 2
            CustLabel:
				font_size: app.fontsize("label_font_size")
                id: the_label_display2
                text: "Directory name: "
            MyTextInput:
				font_size: app.fontsize("label_font_size")
                id: model_file_name_input2
                multiline: False
                text: ""
            CustLabel:
				font_size: app.fontsize("label_font_size")
                id: the_label_display
                text: "Graphs file name: "
            MyTextInput:
				font_size: app.fontsize("label_font_size")
                id: model_file_name_input
                multiline: False
                text: ""

<SaveModelPopup@Popup>
    size_hint: .5, .35
    title: "Saving model"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    directory: model_directory
    file_name: model_file_name_input
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 1
        id: the_grid
        GridLayout:
            cols: 2
            CustLabel:
				font_size: app.fontsize("label_font_size")
                width: .2
                text: "Directory: "
            MyTextInput:
				font_size: app.fontsize("label_font_size")
                id: model_directory
                multiline: False
                text: ""
            CustLabel:
				font_size: app.fontsize("label_font_size")
                width: .2
                text: "Model file name: "
            MyTextInput:
				font_size: app.fontsize("label_font_size")
                id: model_file_name_input
                multiline: False
                text: ""
        Button:
            name: 'button'
            background_color: 0.65, 0.65, 0.8, 0.8
            text: 'Save'
			font_size: app.fontsize("button_font_size")
            on_release: app.root.get_screen("model_edit").model_manager.saveModelFile(root)

<LoadGeneralPopup@Popup>
    size_hint: .5, .5
    title: "Select a file"
    title_size: app.fontsize("popup_title_font_size")
    the_text: file_input
    the_text2: file_input2
    grid: the_grid
    the_label: the_label_display
    the_label2: the_label_display2
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 2
        CustLabel:
			font_size: app.fontsize("label_font_size")
            id: the_label_display2
            text: "Current directory: "
        TextInput:
            id: file_input2
			font_size: app.fontsize("label_font_size")
            multiline: False
        CustLabel:
			font_size: app.fontsize("label_font_size")
            id: the_label_display
            text: "File name: "
        TextInput:
            id: file_input
			font_size: app.fontsize("label_font_size")
            multiline: False
        GridLayout:
            cols: 2
            id: the_grid

<LoadModelPopup@Popup>
    size_hint: .5, .5
    title: "Load model"
    title_size: app.fontsize("popup_title_font_size")
    the_text: model_file_input
    grid: the_grid
    on_dismiss: root.onDismiss
    GridLayout:
        id: the_grid
        cols: 1
        CustLabel:
			font_size: app.fontsize("label_font_size")
            text: "model file: "
        TextInput:
            id: model_file_input
			font_size: app.fontsize("label_font_size")
            multiline: False
        GridLayout:
            cols: 2
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
				font_size: app.fontsize("subheading_font_size")
                text: "load"
                on_press: root.loadModel()
            Button:
                name: 'button'
                background_color: 0.65, 0.65, 0.8, 0.8
				font_size: app.fontsize("subheading_font_size")
                text: "browse"
                on_press: root.browse("the_text")


<LoadModulePopup@Popup>
    size_hint: .5, .5
    title: "Select a module"
    title_size: app.fontsize("popup_title_font_size")
    grid: the_grid
    on_dismiss: root.onDismiss
    GridLayout:
        cols: 3
        id: the_grid

<LoadModuleFilePopup@Popup>
    size_hint: .5, .5
    title: "Select a module"
    title_size: app.fontsize("popup_title_font_size")
    file_viewer: file_viewer_obj
    on_dismiss: root.onDismiss
    FileChooserListView
        id: file_viewer_obj
        rootpath: app.root.get_screen("model_edit").library_path+"behaviour/"
        canvas.before:
            Color:
                rgb:0.5,0.4,0.5
            Rectangle:
                pos:self.pos
                size:self.size
        on_selection:root.select_module(file_viewer_obj.selection)

<BrowsePopup>:
    size_hint: .6, .7
    title: "Select a file"
    on_dismiss: root.onDismiss
    FileChooserIconView
        path: app.root.get_screen("simbiotics").simbiotics_root
        id: file_viewer
        canvas.before:
            Color:
                rgb:0.5,0.4,0.5
            Rectangle:
                pos:self.pos
                size:self.size
        on_selection:root.select_file(file_viewer)

<CustomPopup>:
    size_hint: .6, .7
    title: "Select a file"
    on_dismiss: root.onDismiss
    FileChooserIconView
        path: app.root.get_screen("simbiotics").simbiotics_root
        id: file_viewer
        canvas.before:
            Color:
                rgb:0.5,0.4,0.5
            Rectangle:
                pos:self.pos
                size:self.size
        on_selection:root.select_model(file_viewer.selection, root.overload_dir)

MyScreenManager:
    transition: FadeTransition()
    ModelEditScreen:
    SimbioticsScreen:
    ModelScreen:
    GraphicalEditScreen:
    LibraryTreeScreen:
    VisualisationScreen:
    TutorialScreen:

<SimbioticsScreen>:
    name: 'simbiotics'
    on_touch_down: self.click()
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    FloatLayout:
        orientation: 'vertical'
        Image:
            source: '../resources/simbiotics.png'
            allow_stretch: True
            keep_ratio: True
            pos_hint: {'top': 1.0}
            size_hint: (1.0, 0.5)
        BoxLayout:
            size_hint: 0.3, .05
            pos_hint: {'top': 0.5, 'right': 0.65}
            Label:
                color: 0, 0, 0, 1
                text: 'Jonathan Naylor, Harold Fellermann, Natalio Krasnogor - ICOS, Newcastle University'
                font_size: app.fontsize("heading_font_size")
        BoxLayout:
            size_hint: 0.3, .1
            pos_hint: {'top': 0.4, 'right': 0.65}
            Button:
                name: 'button'
                background_color: 0.1, 0.05, 0.05, 1
                text: 'Develop and run models'
                font_size: app.fontsize("large_font_size")
                on_release: root.open_popup("create_edit_model")
        BoxLayout:
            size_hint: 0.3, .1
            pos_hint: {'top': 0.3, 'right': 0.65}
            Button:
                name: 'button'
                text: 'Visualisation'
                background_color: 0.05, 0.05, 0.1, 1
                font_size: app.fontsize("large_font_size")
                on_release: app.root.get_screen("simbiotics").open_popup("visualisation")
        BoxLayout:
            size_hint: 0.3, .1
            pos_hint: {'top': 0.2, 'right': 0.65}
            Button:
                name: 'button'
                background_color: 0.01, 0.1, 0.05, 1
                text: 'About'
                font_size: app.fontsize("large_font_size")
                on_release: app.root.current = 'tutorial'

            
<RunSelectScreenPopup@Popup>:
    size_hint: 0.6, 0.6
    title: "Run"
    title_size: app.fontsize("popup_title_font_size")
    name: 'run_select'
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Example model'
                font_size: app.fontsize("button_font_size")
                on_release: root.open_popup("run_example_model")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Custom model'
                font_size: app.fontsize("button_font_size")
                on_release: root.open_popup("run_custom_model")
        BoxLayout:
            CustButton:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Back'
                font_size: app.fontsize("button_font_size")
                on_press: app.root.get_screen("simbiotics").closePopup()


<ModelScreenPopup@Popup>:
    size_hint: .5, .5
    title: "Create/Edit"
    title_size: app.fontsize("popup_title_font_size")
    name: 'model'
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'New project'
                font_size:app.fontsize("heading_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("new_workbench")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Load project'
                font_size:app.fontsize("heading_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("load_workbench")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'New model'
                font_size: app.fontsize("heading_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("new_model")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Load model'
                font_size:app.fontsize("heading_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("edit_model")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: '[b][i]Show me what to do[/i][/b]'
                font_size:app.fontsize("large_font_size")
                markup: True
                on_release: app.root.get_screen("model_edit").open_popup("tutorial")


<ModelScreen>:
    name: 'model'
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Create from a template'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("template_model")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Create new model from scratch'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("new_model")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Load/edit existing model'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("model_edit").open_popup("edit_model")
        BoxLayout:
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                text: 'Back'
                on_release: app.root.current = 'simbiotics'
 
                            
<CustomDropDown@DropDown>:
    Button:
        name: 'button'
        text: 'My first Item'
        size_hint_y: None
        height: 44
    Label:
        text: 'Unselectable item'
        size_hint_y: None
        height: 44
    Button:
        name: 'button'
        text: 'My second Item'
        size_hint_y: None
        height: 44
     
<DynamicLabel>
       	
<InteractionLine>  
    canvas:
		Color:
			rgb: .1, .1, 1, .9
		Line:
			points: self.the_position

       	
<DisplayPanel>:
    canvas.before:
        Color:
            rgba: 0.12, 0.12, 0.19, 1.0
        Rectangle:
            pos: self.pos
            size: self.size
            

<GraphicalEditScreen>:
    name: 'graphical_edit'
    action_bar: the_action_bar
    canvas_grid: the_canvas_grid
    canvas.before:
        Color:
            rgba: 0.06, 0.06, 0.095, 1.0
        Rectangle:
            pos: self.pos
            size: self.size
	FloatLayout:
		cols: 1
		id: the_canvas_grid
    GridLayout:
        cols: 1
        ActionBar:
            pos_hint: {'top': 1}
            ActionView:
				id: the_action_bar
                use_separator: True
                ActionPrevious:
                    title: 'Simbiotics Bar'
                    with_previous: False
                    app_icon: "../resources/icon.png"
                    app_icon_width: 0.01
                    size_hint_x: None
                    width: 0
                ActionButton:
                    text: '  '
                    name: 'filebar'
                    pos_hint: {'left': 1}
                ActionGroup:
                    text: 'Group 0'
					ActionButton:
                        text: 'Back to model editor'
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").ensureScreen()
	FloatLayout:
        pos_hint: {'top': 1, 'right': 1.0}
        cols: 3
        orientation: 'vertical'
		TransparentLabel:
		TransparentLabel:
		
        GridLayout:
			pos_hint: {'top': 1, 'right': 1.0}
			size_hint_y: 0.025
			size_hint_x: 1
			cols: 1
			row_force_default: False
			GridLayout:
				cols: 7
				TransparentLabel:
					size_hint_x: None
					width: root.width/10
				TransparentLabel:
				TransparentLabel:
					size_hint_x: None
					width: root.width/7
				TransparentLabel:
				Label:
					text: "Search:"
					size_hint_x: None
					width: 100
					font_size: app.fontsize("label_font_size")
				GridLayout:
					cols: 1
					size_hint_x: None
					width: root.width/10
					SearchInput:
						text: ""
						font_size: app.fontsize("label_font_size")
						pos_hint: {'top': 0.8, 'right': 1.0}
						id: the_search_input
				TransparentLabel:			
<ModelEditScreen>:
    name: 'model_edit'
    tabbed_panel: the_tabbed_panel
    model_edit_tree_obj: model_tree
    config_edit_tree_obj: library_tree
    property_grid: the_property_grid
    description_grid: the_description_grid
    image_grid: the_image_grid	
    action_bar: the_action_bar
    info_grid: lower_info_grid
    panel_1: panel1
    panel_2: panel2
    panel_3: panel3
    info1: theinfo1
    info2: theinfo2
    info3: theinfo3
    #info4: theinfo4
    #info5: theinfo5
    #ctrl: holding_ctrl
    #alt: holding_alt
    #rshift: holding_rshift
    #shift: holding_shift
    description: description_icon
    properties: properties_icon
    edit: edit_icon
    search_input: the_search_input
    filebar_project: fbar_project
    filebar_config: fbar_config
    filebar_model: fbar_model
    filebar_graphs: fbar_graphs
    filebar_sweeps: fbar_sweeps
    filebar_run: fbar_run
    filebar_visualisation: fbar_visualisation
    filebar_log: fbar_log
    filebar_settings: fbar_settings
    filebar_help: fbar_help
    canvas.before:
        Color:
            rgba: 0.06, 0.06, 0.095, 1.0
        Rectangle:
            pos: self.pos
            size: self.size
    GridLayout:
        cols: 1
        ActionBar:
            pos_hint: {'top': 1}
            ActionView:
				id: the_action_bar
                use_separator: True
                ActionPrevious:
                    title: 'Simbiotics Bar'
                    with_previous: False
                    app_icon: "../resources/icon.png"
                    app_icon_width: 0.01
                    size_hint_x: None
                    width: 0
                ActionButton:
                    text: '  '
                    name: 'filebar'
                    pos_hint: {'left': 1}
                ActionGroup:
                    text: 'Group 0'
                    ActionButton:
                        text: 'Project'
                        id: fbar_project
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_workbench", "Workbench")
                ActionGroup:
                    text: 'Group 1'
                    ActionButton:
                        text: 'Config'
                        id: fbar_config
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Config")
                    ActionButton:
                        text: 'Model'
                        id: fbar_model
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Model")
                ActionGroup:
                    text: 'Group 2'
					ActionButton:
                        text: 'Graphs'
                        id: fbar_graphs
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Graphs")
                    ActionButton:
                        name: 'filebar'
                        id: fbar_sweeps
                        text: 'Parameter Sweep'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Parameter Sweep")
                ActionGroup:
                    text: 'Group 3' 
                    ActionButton:
                        text: 'Run'
                        id: fbar_run
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Run")
                    ActionButton:
                        text: 'Visualisation'
                        id: fbar_visualisation
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Visualisation")
                    ActionButton:
                        text: 'Log'
                        id: fbar_log
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Log")
				#ActionGroup:
                 #   text: 'Group 4' 
                    ActionButton:
                        text: 'Settings'
                        id: fbar_settings
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Settings")
                    ActionButton:
                        text: 'Help'
                        id: fbar_help
                        name: 'filebar'
                        font_size: app.fontsize("file_bar_font_size")
                        on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Help")
                    #ActionButton:
                    #    text: 'Settings'
                    #    name: 'filebar'
                    #    font_size: app.fontsize("file_bar_font_size")
                    #    on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "Settings")
					#ActionButton:
                    #    text: 'Controls'
                    #    name: 'filebar'
                    #    font_size: app.fontsize("file_bar_font_size")
                    #    on_press: app.root.get_screen("model_edit").open_popup("filebar_controls", "Controls")
					#ActionButton:
                    #    text: 'About'
                    #    name: 'filebar'
                    #    font_size: app.fontsize("file_bar_font_size")
                    #    on_press: app.root.get_screen("model_edit").open_popup("filebar_config", "About")  
		
			
    GridLayout:
        pos_hint: {'top': 1.0, 'right': 1.0}
        cols: 3
        orientation: 'vertical'
		TransparentLabel:
		TransparentLabel:
		
        GridLayout:
			pos_hint: {'top': 1, 'right': 1.0}
			size_hint_y: 0.05
			size_hint_x: 1
			cols: 1
			row_force_default: False
			GridLayout:
				cols: 7
				TransparentLabel:
					size_hint_x: None
					width: root.width/10
				TransparentLabel:
				TransparentLabel:
					size_hint_x: None
					width: root.width/7
				TransparentLabel:
				Label:
					text: "Search:"
					size_hint_x: None
					width: 100
					font_size: app.fontsize("label_font_size")
				GridLayout:
					cols: 1
					size_hint_x: None
					width: root.width/10
					SearchInput:
						text: ""
						font_size: app.fontsize("label_font_size")
						pos_hint: {'top': 0.8, 'right': 1.0}
						id: the_search_input
						func: root.openSearch
						mode: {'mode':'all'}
				TransparentLabel:
			GridLayout:
				cols: 7
				TransparentLabel:
					size_hint_x: None
					width: root.width/10
				GridLayout:
					cols: 1
					TransparentLabel:
					InfoDisplay:
						text: "O"
						pos_hint: {'top': 0.8, 'right': 1.0}
						id: description_icon
				TransparentLabel:
					size_hint_x: None
					width: root.width/7
				GridLayout:
					cols: 1
					TransparentLabel:
					InfoDisplay:
						text: "O"
						pos_hint: {'top': 0.8, 'right': 1.0}
						id: properties_icon
				TransparentLabel:
					size_hint_x: None
					width: root.width/7
				GridLayout:
					cols: 1
					TransparentLabel:
					InfoDisplay:
						text: "O"
						pos_hint: {'top': 0.8, 'right': 1.0}
						id: edit_icon
				TransparentLabel:
        GridLayout:
            size_hint_x: None
            size_hint_y: None
            width: root.width * app.config_ratio
            height: root.height * 0.88
            cols: 1
            ScrollView:
                id: scroll_tree
                CustomTreeView:
                    id: library_tree
                    root_options: { 'text': 'Config viewer', 'font_size': app.fontsize("tree_parent_font_size"), 'color': app.config_parent_colour}
                    hide_root: False
					indent_level: app.indent_level
                    size_hint_y: None
                    height: self.parent.height
        ScrollView:
            size_hint_y: None
            width: root.width * app.model_ratio
            height: root.height * 0.88
            id: kr_scroll
            do_scroll_x: False
            TreeView:
                id: model_tree
                root_options: { 'text': 'Model viewer', 'font_size': app.fontsize("tree_parent_font_size"), 'color': app.model_parent_colour}
                hide_root: False
                size_hint_y: None
                indent_level: app.indent_level
                height: self.parent.height*20
        BoxLayout:
            size_hint_y: None
            #width: root.width * app.display_ratio
            height: root.height * 0.88
            
            TabbedPanel:
                do_default_tab: False  
				tab_width: self.parent.width / (app.tab_scaling)
				id: the_tabbed_panel
                TabbedPanelItem:
                    name: 'button'
                    background_color: app.panel_colour1
                    text: "Description"
                    font_size: app.fontsize("subheading_font_size")
                    id: panel1   
                    size_hint: (0.5, 0.4)
					ScrollView:
                        do_scroll_x: False
                        id: scroll_tree
						size_hint: (1, 1)
						GridLayout:
							name: 'panel' 
							canvas.before:
								Color:
									rgba: 0.06, 0.06, 0.095, 1.0
								Rectangle:
									pos: self.pos
									size: self.size
							cols: 1
							row_force_default: False
							row_default_height: root.height/4
							id: the_image_grid
							GridLayout:
								name: 'panel' 
								canvas.before:
									Color:
										rgba: 0.06, 0.06, 0.095, 1.0
									Rectangle:
										pos: self.pos
										size: self.size
								cols: 2
								row_force_default: True
								row_default_height: 50
								id: the_description_grid
								size_hint_y: None
								height: root.height / 4 
							Image:
								source: root.description_image
								height: root.height / 1.5 
                TabbedPanelItem:
                    name: 'button'
                    background_color: app.panel_colour2
                    text: "Properties"
                    id: panel2   
                    font_size: app.fontsize("subheading_font_size")
                    size_hint: (1.0, 0.4)
                    GridLayout:
                        name: 'panel'
                        canvas.before:
		                    Color:
                                rgba: 0.06, 0.06, 0.095, 1.0
                            Rectangle:
                                pos: self.pos
                                size: self.size
                        cols: 2
                        row_force_default: True
                        row_default_height: 40
                        id: the_property_grid
                
                TabbedPanelItem:
                    name: 'button'
                    background_color: app.panel_colour3
                    id: panel3               
                    text: "Edit"
                    font_size: app.fontsize("subheading_font_size")
                    size_hint: (0.5, 0.4)
                    GridLayout:
						cols: 1
						row_force_default: False
						canvas.before:
							Color:
								rgba: 0.06, 0.06, 0.095, 1.0
							Rectangle:
								pos: self.pos
								size: self.size
						CustLabel:
							size_hint_y: None
							height: 100
							text: "Advanced use only - please be careful modifying these, you may break your files or destabilise the Simbiotics integrator"
							font_size: app.fontsize("subsubheading_font_size")
							color: .55, .45, .2, 8
						TransparentLabel:
							size_hint_y: None
							height: 25
						GridLayout:
							name: 'panel'
							canvas.before:
								Color:
									rgba: 0.06, 0.06, 0.095, 1.0
								Rectangle:
									pos: self.pos
									size: self.size
							cols: 3
							row_force_default: True
							row_default_height: 40
							CustLabel:
								text: "id: "
								font_size: app.fontsize("label_font_size")
								color: .65, .65, .7, 1
							MyTextInput:
								multiline: False
								do_scroll_x: False
								font_size: app.fontsize("label_font_size")
								readonly: True
								id: model_display_id
							TransparentLabel:
							CustLabel:
								text: "data: "
								color: .65, .65, .7, 1
								font_size: app.fontsize("label_font_size")
							MyTextInput:
								do_scroll_x: False
								font_size: app.fontsize("label_font_size")
								multiline: False
								id: model_display_data
								on_text: self.edit()
							TransparentLabel:
							TransparentLabel:
							TransparentLabel:
							TransparentLabel:
							TransparentLabel:
							Button:
								background_color: 0.55, 0.55, 0.87, 0.85
								text: "Apply changes"
								font_size: app.fontsize("button_font_size")
								on_press: app.root.get_screen("model_edit").saveModelAndConfig()
        TransparentLabel:
            size_hint_x: None
            width: root.width*app.config_ratio
            pos_hint: {'bottom': 0.8, 'right': 1}
        TransparentLabel:
            size_hint_x: None
            width: root.width*app.model_ratio
            pos_hint: {'bottom': 0.8, 'right': 1}
        FloatLayout:
            size_hint_x: None
            width: root.width*app.display_ratio
            pos_hint: {'bottom': 0.8, 'right': 1}
            cols: 3                
            #CustButton:
            #    background_color: 0.45, 0.45, 0.52, 0.7
            #    font_size: app.fontsize("button_font_size")
            #    text: 'Edit model in graphical environment'
            #    on_release: app.root.get_screen("model_edit").openGraphicalEditor()
            #    size_hint: None, None
            #    height: 55
            #    width: 450
            #    pos: (600, 100)       
            #CustButton:
            #    background_color: 0.45, 0.45, 0.52, 0.7
            #    font_size: app.fontsize("button_font_size")
            #    text: 'Back'
            #    on_release: app.root.get_screen("model_edit").goBackHome()
            #    size_hint: None, None
            #    height: 55
            #    width: 150
            #    pos: (root.width - (self.width*8), 100)
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                color: 0.65, 0.48, 0.48, 0.85
                text: 'Run'
                on_release: app.root.get_screen("model_edit").runModel()
                size_hint: None, None
                height: 55
                width: 150
                pos: (root.width - (self.width*6), 100)
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                color: 0.72, 0.44, 0.48, 0.88
                text: 'Run w/ graphs'
                on_release: app.root.get_screen("model_edit").runAndAnalyseMultiGraph(None)
                size_hint: None, None
                height: 55
                width: 150
                pos: (root.width - (self.width*5), 100)
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                color: 0.75, 0.38, 0.48, 0.9
                text: 'Stop all'
                on_release: app.root.get_screen("model_edit").stopSimulations(True)
                size_hint: None, None
                height: 55
                width: 150
                pos: (root.width - (self.width*4), 100)
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                color: 0.48, 0.65, 0.48, 0.85
                text: 'Save changes'
                on_release: app.root.get_screen("model_edit").saveAllChanges()
                size_hint: None, None
                height: 55
                width: 150
                pos: (root.width - (self.width*2), 100)
            CustButton:
                background_color: 0.45, 0.45, 0.52, 0.7
                font_size: app.fontsize("button_font_size")
                color: 0.45, 0.70, 0.5, 0.88
                text: 'Settings'
                on_release: app.root.get_screen("model_edit").open_popup("save_changes_mode")
                size_hint: None, None
                height: 55
                width: 100
                pos: (root.width - (self.width+50), 100)
    GridLayout
		size_hint_y: None
		height: 55
		cols: 14
		row_force_default: False
		id: lower_info_grid
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: 0.07
		#	TransparentLabel:
		#		size_hint_y: None
		#		size_hint_x: None
		#		width: 10
		#		height: 10
		#	InfoDisplay:
		#		id: holding_ctrl
		#		size_hint_x: None
		#		width: 70
		#		text: "ctrl"
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: 0.07
		#	TransparentLabel:
		#		size_hint_y: None
		#		size_hint_x: None
		#		width: 10
		#		height: 10
		#	InfoDisplay:
		#		id: holding_alt
		#		size_hint_x: None
		#		width: 70
		#		text: "alt"
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: 0.13
		#	TransparentLabel:
		#		size_hint_y: None
		#		size_hint_x: None
		#		width: 100
		#		height: 10
		#	InfoDisplay:
		#		id: holding_shift
		#		size_hint_x: None
		#		width: 100
		#		text: "shift"
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: 0.13
		#	TransparentLabel:
		#		size_hint_y: None
		#		size_hint_x: None
		#		width: 100
		#		height: 10
		#	InfoDisplay:
		#		id: holding_rshift
		#		size_hint_x: None
		#		width: 100
		#		text: "rshift"
		#InfoLabel:
		#    text: '[b]Last action:[/b] '
		#	size_hint_x: None
		#	width: 90
		GridLayout:
			cols: 1
			row_force_default: False
			size_hint_x: 0.7
			TransparentLabel:
				size_hint_y: None
				height: 10
			InfoDisplay:
				size_hint_y: None
				height: 100
				id: theinfo1
				text: ""
		InfoLabel:
			size_hint_x: None
		    text: '[b]Project:[/b] '
			width: 150
		GridLayout:
			cols: 1
			row_force_default: False
			size_hint_x: 0.7
			TransparentLabel:
				size_hint_y: None
				height: 10
			InfoDisplay:
				id: theinfo2
				text: ""
		InfoLabel:
		    text: '[b]Selected:[/b] '
		GridLayout:
			cols: 1
			row_force_default: False
			size_hint_x: 0.7
			TransparentLabel:
				size_hint_y: None
				height: 2
			InfoDisplay:
				id: theinfo3
				text: ""
		#InfoLabel:
		#    text: '[b]Copied:[/b] '
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: 0.7
		#	TransparentLabel:
		#		size_hint_y: None
		#		height: 10
		#	InfoDisplay:
		#		text: root.display_manager.printSelectedNode()
		#		id: theinfo4
		#InfoLabel:
		#    text: '[b]CPU usage:[/b] '
		#	size_hint_x: None
		#	width: 100
		#GridLayout:
		#	cols: 1
		#	row_force_default: False
		#	size_hint_x: None
		#	width: 100
		#	TransparentLabel:
		#		size_hint_y: None
		#		size_hint_x: None
		#		width: 100
		#		height: 10
		#	InfoDisplay:
		#		text: root.performance_monitor.getCpuUsage()
		#		id: theinfo5
		#		size_hint_x: None
		#		width: 100
			
<InfoLabel@Label>
    size_hint_x: None
    width: 85
	background_color: 0.06, 0.06, 0.095, 1.0
	color: 1, 1, 1, 1
	markup: True
	font_size: app.fontsize("small_font_size")
	
<InfoDisplay@TextInput>
	readonly: True
	background_color: 0.06, 0.06, 0.095, 1.0
	foreground_color: 1, 1, 1, 1
	font_size: app.fontsize("small_font_size")
			
	
<InspectWorkbenchPopup@Popup>:
	size_hint: .7, .45
    title: "Inspect Project"
    title_size: app.fontsize("popup_title_font_size")
    name: 'library'
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size
    GridLayout:
        cols: 2 
        row_force_default: False
        Label:
			size_hint_x: None
			width: 300
			text: "Project ID: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").workbench_manager.current_bench._workbench_id
            readonly: True
            font_size: app.fontsize("input_font_size") 
            multiline: False
        Label:
			size_hint_x: None
			width: 300
			text: "Project file: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").workbench_manager.current_bench.getFile()
            readonly: True
            font_size: app.fontsize("input_font_size")     
            multiline: False
        Label:
			size_hint_x: None
			width: 300
			text: "Model file: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").generateFullModelPath()
            readonly: True
            font_size: app.fontsize("input_font_size")    
            multiline: False
        Label:
			size_hint_x: None
			width: 300
			text: "Config file: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").generateFullConfigPath()
            readonly: True
            font_size: app.fontsize("input_font_size")
            multiline: False
                
        Label:
			size_hint_x: None
			width: 300
			text: "Graphs file: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").graph_manager.generateFullPath()
            readonly: True
            font_size: app.fontsize("input_font_size")
            multiline: False
                
        Label:
			size_hint_x: None
			width: 300
			text: "Parameter sweep file: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").parameter_sweeper.generateFullPath()
            readonly: True
            font_size: app.fontsize("input_font_size")
            multiline: False
                
        Label:
			size_hint_x: None
			width: 300
			text: "Graphs: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").graph_manager.getGraphsString()
            readonly: True
            font_size: app.fontsize("input_font_size")   
            multiline: False              
        Label:
			size_hint_x: None
			width: 300
			text: "Attached graphs: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").graph_manager.getAttachedGraphsString()
            readonly: True
            font_size: app.fontsize("input_font_size")
            multiline: False    
          
        Label:
			size_hint_x: None
			width: 300
			text: "Parameter sweeps: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").parameter_sweeper.getSweepsString()
            readonly: True
            font_size: app.fontsize("input_font_size") 
            multiline: False     
        Label:
			size_hint_x: None
			width: 300
			text: "Attached sweeps: "
			font_size: app.fontsize("label_font_size")
		TextInput:
			text: app.root.get_screen("model_edit").parameter_sweeper.getAttachedSweepsString()
            readonly: True
            font_size: app.fontsize("input_font_size")
            multiline: False
            
            
<RenderImagePopup@Popup>:
    size_hint: .8, .2
    title: "Render Image"
    title_size: app.fontsize("popup_title_font_size")
    name: 'library'
    image_file: the_image_file
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        orientation: 'vertical'
        GridLayout:
            cols: 1
            GridLayout:
                cols: 3
                CustLabel:
                    text: "Simbiotics image file"
                    font_size: app.fontsize("label_font_size")
                MyTextInput:
                    id: the_image_file   
                    font_size: app.fontsize("input_font_size")  
                Button:
                    name: 'button'
                    font_size: app.fontsize("button_font_size")
                    text: "browse"
                    background_color: 0.65, 0.65, 0.8, 0.8
                    on_press: app.root.get_screen("simbiotics").browse_folder(root.image_file, False) 
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Render image'
                size_hint: 1, .4
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").renderImage(root)
                
<RenderVideoPopup@Popup>:
    size_hint: .8, .5
    title: "Render Video"
    title_size: app.fontsize("popup_title_font_size")
    name: 'library'
    image_file: the_image_file
    directory: the_directory
    start_index: the_start_index
    end_index: the_end_index
    interval: the_interval
    sleep_time: the_sleep_time
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        orientation: 'vertical'
        GridLayout:
            cols: 2 
            CustLabel:
                text: "Directory with image files:"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_directory
                font_size: app.fontsize("input_font_size")
            CustLabel:
                text: "Root name"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_image_file
                font_size: app.fontsize("input_font_size")
            CustLabel:
                text: "Start index"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_start_index
                font_size: app.fontsize("input_font_size")
                text: "1"
            CustLabel:
                text: "End index"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_end_index
                font_size: app.fontsize("input_font_size")
            CustLabel:
                text: "Interval size (whether to skip image files)"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_interval
                text: "1"
                font_size: app.fontsize("input_font_size")
            CustLabel:
                text: "Frame duration"
                font_size: app.fontsize("label_font_size")
            MyTextInput:
                id: the_sleep_time
                text: "250"
                font_size: app.fontsize("input_font_size")
        Button:
            name: 'button'
            background_color: 0.45, 0.45, 0.52, 0.7
            text: 'Render video'
            font_size: app.fontsize("button_font_size")
            size_hint: 1, .2
            on_release: app.root.get_screen("simbiotics").renderVideo(root)
                
<VisualisationScreenPopup@Popup>:
    size_hint: .5, .3
    title: "Render Image/Video"
    title_size: app.fontsize("popup_title_font_size")
    name: 'library'
    
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Render image'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").open_popup("render_image")
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Render video'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").open_popup("render_video")
                
<LibraryScreenPopup@Popup>:
    size_hint: .6, .6
    title: "Library"
    title_size: app.fontsize("popup_title_font_size")
    name: 'library'
    on_dismiss: root.onDismiss
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Browse library modules'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").loadLibrary()
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Create new module'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").closePopup()
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.45, 0.52, 0.7
                text: 'Edit existing module'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.get_screen("simbiotics").closePopup()

<LibraryTreeScreen>:
    name: 'library_tree'

    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    GridLayout:
        cols: 2
        orientation: 'vertical'
        ScrollView:
            id: scroll_tree
            CustomTreeView:
                id: the_tree
                root_options: { 'text': 'Simbiotics library', 'font_size': 15, 'color': [0, 0, 0, 1]}
                hide_root: False
                indent_level: 4
                size_hint_y: None
                height: self.parent.height*20
        GridLayout:
            cols: 1
            orientation: 'vertical'
            GridLayout:
                cols: 3
                size_hint_y: None
                height: self.parent.height/10
                CustButton:
                    background_color: 0.45, 0.45, 0.52, 0.7
                    text: 'Description'
                    on_release: app.root.get_screen("library_tree").loadDescription()
                    size_hint_y: None
                    height: self.parent.height
                CustButton:
                    background_color: 0.45, 0.45, 0.52, 0.7
                    text: 'Properties'
                    on_release: app.root.get_screen("library_tree").loadProperties()
                    size_hint_y: None
                    height: self.parent.height
                CustButton:
                    background_color: 0.45, 0.45, 0.52, 0.7
                    text: 'Java'
                    on_release: app.root.get_screen("library_tree").loadJava()
                    size_hint_y: None
                    height: self.parent.height
            ScrollView:
                id: scroll_display
                DisplayLabel:
                    id: library_display
                    text: "Welcome to the Simbiotics library"
        TransparentLabel:
            height: '48dp'
            size_hint: .001, .0003
            pos_hint: {'bottom': 0.5 + self.size_hint[1]/2, 'right': 1}
        CustButton:
            background_color: 0.45, 0.45, 0.52, 0.7
            text: 'Back'
            on_release: app.root.current = "simbiotics"
            height: '48dp'
            size_hint: .1, .15
            pos_hint: {'bottom': 0.5 + self.size_hint[1]/2, 'right': 1}

<TutorialScreen>:
    name: 'tutorial'
    canvas.before:
        Color:
            rgba: 0, 0, 0, 1
        Rectangle:
            pos: self.pos
            size: self.size

    GridLayout:
        orientation: 'vertical'
        cols: 1
		row_force_default: False
		row_default_height: root.height / 15
        BoxLayout:
			size_hint: (None, None)
			height: root.height*0.75
            TextInput:
				readonly: True
				size_hint: (None, None)
				height: root.height*0.75
				width: root.width
				colour: [0.0, 0.0, 0.0, 1.0]
                text: app.description_manager.getAboutInfo()
                font_size: app.fontsize("heading_font_size")
       
        BoxLayout:
            CustButton:
                background_color: 0.45, 0.41, 0.57, 0.75
                text: 'Back'
                font_size: app.fontsize("large_font_size")
                on_release: app.root.current = 'simbiotics'

<VisualisationScreen>:
    name: 'visualisation'
    canvas.before:
        Color:
            rgba: 1, 1, 1, 1
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        orientation: 'vertical'
        BoxLayout:
            Button:
				name: 'button'
                background_color: 0.45, 0.41, 0.57, 0.75
                text: 'Render image'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.current = 'simbiotics'
        BoxLayout:
            Button:
				name: 'button'
                background_color: 0.45, 0.41, 0.57, 0.75
                text: 'Inspect and edit image'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.current = 'simbiotics'
        BoxLayout:
            Button:
                name: 'button'
                background_color: 0.45, 0.41, 0.57, 0.75
                text: 'Render video'
                font_size: app.fontsize("button_font_size")
                on_release: app.root.current = 'simbiotics'
      


''')
        return root_widget


ScreenManagerApp().run()
