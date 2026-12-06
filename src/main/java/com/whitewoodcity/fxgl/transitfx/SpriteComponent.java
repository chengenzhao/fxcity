package com.whitewoodcity.fxgl.transitfx;

import com.almasb.fxgl.entity.component.Component;
import io.javafx.whitewoodcity.JsonFile;
import io.javafx.whitewoodcity.jvg.JVG;
import io.javafx.whitewoodcity.jvg.JsonKeys;
import io.vertx.core.json.JsonObject;
import javafx.application.Platform;
import javafx.scene.image.Image;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

public class SpriteComponent extends Component {
  public static final String FACTOR_KEY = "factor";

  public static JsonObject loadJson(JsonFile jsonFile, double factor, JsonFile... actions) {

    var jsonString = jsonFile.getJsonString();
    var jsonObject = new JsonObject(jsonString);
    var actionArray = jsonObject.getJsonArray(JsonKeys.ACTIONS.key());
    for (var action : actions) {
      actionArray.add(new JsonObject().put(action.getFileName(),new JsonObject(action.getJsonString())));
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
