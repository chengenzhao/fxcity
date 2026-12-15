package com.whitewoodcity.fxgl.transitfx;

import com.almasb.fxgl.entity.component.Component;
import io.javafx.whitewoodcity.JsonFile;
import io.javafx.whitewoodcity.jvg.JVG;
import io.javafx.whitewoodcity.jvg.JsonKeys;
import io.javafx.whitewoodcity.transition.AbstractTransitions;
import io.javafx.whitewoodcity.transition.FrameJsonKeys;
import io.javafx.whitewoodcity.transition.Rotates;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.*;
import java.util.concurrent.CountDownLatch;

public abstract class AbstractSpriteComponent extends Component {
  public static final String FACTOR_KEY = "_factor";
  protected final double factor;

  protected List<String> order = new ArrayList<>();
  protected Map<String, ImageView> imageViewMap = new HashMap<>();
  protected Map<String, Rotates> rotatesMap = new HashMap<>();

  protected AbstractSpriteComponent(double factor) {
    this.factor = factor;
  }

  public double getFactor() {
    return factor;
  }

  public void buildImageViews(Map<String, Image> imageMap, JsonObject rotateNumJson) {
    CountDownLatch latch = new CountDownLatch(imageMap.size());
    for (var name : imageMap.keySet()) {
      var obj = imageMap.get(name);
      int rotateNum = rotateNumJson.getInteger(name);

      if (Platform.isFxApplicationThread()) {
        buildImageView(name,obj,rotateNum);
        latch.countDown();
      } else {
        Platform.runLater(() -> {
          buildImageView(name,obj, rotateNum);
          latch.countDown();
        });
      }
    }

    try {
      latch.await();
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private void buildImageView(String name, Image image, int rotateNum) {
    var view = new ImageView(image);
    imageViewMap.put(name, view);
    rotatesMap.put(name, new Rotates(view, rotateNum));
  }

  public void buildRotations(JsonObject actionsJsonObject){
    for(var actionName:actionsJsonObject.fieldNames()){
      var action = actionsJsonObject.getJsonObject(actionName);
      for(var componentName:action.fieldNames()){
        var value = action.getValue(componentName);
        switch (value){
          case JsonObject obj -> rotatesMap.get(componentName).record(actionName, obj.toString(), factor, false);
          case JsonArray array -> rotatesMap.get(componentName).record(actionName, array.toString(), factor, false);
          default -> throw new RuntimeException(value + " is not a valid Json Obj or Array");
        }
      }
    }
  }

  public void buildAttachOrder(JsonArray array){
    if (array == null) return;
    array.stream()
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .forEach(order::add);
  }

  @Override
  public void onAdded() {
    for(var component: order){
      entity.getViewComponent().addChild(imageViewMap.get(component));
    }
    loop();
  }

  protected void loop(){
    loop(FrameJsonKeys.DEFAULT_TRANSITION_NAME.key());
  }

  protected void loop(JsonFile jsonFile){
    loop(jsonFile.getFileName());
  }

  protected void loop(String action){
    var rotate = rotatesMap.get(order.getLast());
    if(rotate.containsTransition(action)) rotatesMap.values().forEach(r -> r.loop(action));
    else if(rotate.containsPose(action)) rotatesMap.values().forEach(r -> r.pose(action));
    else throw new RuntimeException("The action:"+ action + " hasn't been recorded yet!");
  }

  protected void play(JsonFile jsonFile){
    play(jsonFile.getFileName());
  }

  protected void play(String action){
    rotatesMap.values().forEach(r -> {
      if(r.containsTransition(action)) {
        r.stop();
        r.play(action);
      }
    });
  }

  protected void playIdle(JsonFile jsonFile) {
    playIdle(jsonFile.getFileName());
  }

  protected void playIdle(String action) {
    rotatesMap.values().forEach(r -> {
      if(r.containsTransition(action)) {
        r.playIdle(action);
      }
    });
  }

  protected void playNoOverride(JsonFile jsonFile){
    playNoOverride(jsonFile.getFileName());
  }

  protected void playNoOverride(String action){
    rotatesMap.values().forEach(r -> {
      if(r.containsTransition(action)) {
        r.playNoOverride(action);
      }
    });
  }

  protected void gotoLoop(JsonFile jsonFile){
    gotoLoop(jsonFile.getFileName());
  }

  protected void gotoLoop(String action) {
    rotatesMap.values().forEach(r -> {
      if(r.containsTransition(action)) {
        r.gotoLoop(action);
      }
    });
  }

  protected void pose(JsonFile jsonFile){
    pose(jsonFile.getFileName());
  }

  protected void pose(String action) {
    rotatesMap.values().forEach(r -> {
      if(r.containsPose(action)) {
        r.pose(action);
      }
    });
  }

  protected void stop(){
    rotatesMap.values().forEach(AbstractTransitions::stop);
  }

  public static JsonObject loadJson(JsonFile jsonFile, double factor, JsonFile... actions) {

    var jsonString = jsonFile.getJsonString();
    var jsonObject = new JsonObject(jsonString);
    var actionArray = jsonObject.getJsonObject(JsonKeys.ACTIONS.key());
    for (var action : actions) {
      actionArray.put(action.getFileName(),new JsonObject(action.getJsonString()));
    }
    jsonObject.put(FACTOR_KEY, factor);

    return jsonObject;
  }

  public static Map<String, Image> extractImage(JsonObject json) {
    if (json.remove(JsonKeys.JVG.key()) instanceof JsonObject jvgObject) {
      var map = new HashMap<String, Image>();

      var factor = json.getDouble(FACTOR_KEY);

      CountDownLatch latch = new CountDownLatch(jvgObject.size());
      for (var key : jvgObject.fieldNames()) {
        if (Platform.isFxApplicationThread()) {
          map.put(key, new JVG(jvgObject.getJsonArray(key).toString()).zoom(factor).toImage());
          latch.countDown();
        } else {
          Platform.runLater(() -> {
            map.put(key, new JVG(jvgObject.getJsonArray(key).toString()).zoom(factor).toImage());
            latch.countDown();
          });
        }
      }

      try {
        latch.await();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }

      return map;
    } else {
      throw new RuntimeException("The jvg field in the json is not a json object");
    }
  }
}
