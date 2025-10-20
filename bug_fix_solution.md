# 日历布局Bug修复方案

## 问题分析

用户反馈日历应用的布局显示不正确，期望的布局是：
```
[◀] 2025年10月 [▶]
一 二 三 四 五 六 日
```

但实际显示的是：
```
一 二 三 四 五 六 日[◀] 2025年10月 [▶]
```

## 根本原因

在`activity_main.xml`中，星期标题栏（weekHeader）被放在了CollapsingToolbarLayout内部，并设置了`app:layout_collapseMode="pin"`。这导致：

1. 星期标题栏在滚动时固定在CollapsingToolbarLayout的顶部
2. 月份导航按钮（headerLayout）虽然有缩放动画，但被星期标题栏遮挡
3. 显示顺序变成了星期标题栏在上，月份导航按钮在下

## 解决方案

将星期标题栏（weekHeader）从CollapsingToolbarLayout内部移出，放到AppBarLayout内部但CollapsingToolbarLayout外部。这样：

1. 月份导航按钮保持在CollapsingToolbarLayout内部，保留缩放动画效果
2. 星期标题栏固定在月份导航按钮的下方，不会随滚动移动
3. 显示顺序变为月份导航按钮在上，星期标题栏在下

## 具体修改

需要修改`activity_main.xml`文件，将weekHeader从CollapsingToolbarLayout内部移到AppBarLayout内部但CollapsingToolbarLayout外部。

修改前：
```xml
<com.google.android.material.appbar.CollapsingToolbarLayout
    ...>
    
    <!-- 月份导航按钮 -->
    <LinearLayout
        android:id="@+id/headerLayout"
        ...>
        ...
    </LinearLayout>

    <!-- 星期标题栏 -->
    <LinearLayout
        android:id="@+id/weekHeader"
        ...>
        ...
    </LinearLayout>
    
    ...
</com.google.android.material.appbar.CollapsingToolbarLayout>
```

修改后：
```xml
<com.google.android.material.appbar.CollapsingToolbarLayout
    ...>
    
    <!-- 月份导航按钮 -->
    <LinearLayout
        android:id="@+id/headerLayout"
        ...>
        ...
    </LinearLayout>
    
    ...
</com.google.android.material.appbar.CollapsingToolbarLayout>

<!-- 星期标题栏 -->
<LinearLayout
    android:id="@+id/weekHeader"
    ...>
    ...
</LinearLayout>
```

## 预期结果

修改后，日历应用将按照用户期望的方式显示：
```
[◀] 2025年10月 [▶]
一 二 三 四 五 六 日
```

并且月份导航按钮将保留缩放动画效果，星期标题栏将固定在月份导航按钮的下方。